package ru.netology.vacancyparser.tracing;

import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.StatusCode;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.context.Scope;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import ru.netology.vacancyparser.metrics.ParserMetrics;

import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

// Записывает время этапа (load, parse, save) в Jaeger, Prometheus и лог
@Component
public class Stages {

    private static final Logger log = LoggerFactory.getLogger(Stages.class);

    private final Tracer tracer;
    private final ParserMetrics metrics;

    public Stages(Tracer tracer, ParserMetrics metrics) {
        this.tracer = tracer;
        this.metrics = metrics;
    }

    @FunctionalInterface
    public interface StageWork<T> {
        T run() throws Exception;
    }

    public <T> T supply(String stage, String what, Supplier<T> work) {
        try {
            return run(stage, what, work::get);
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    // what - id вакансии или, например, "вакансий: 12"
    public <T> T run(String stage, String what, StageWork<T> work) throws Exception {
        Span span = tracer.spanBuilder("vacancy." + stage)
                .setAttribute("vacancy.stage", stage)
                .setAttribute("vacancy.target", what)
                .startSpan();
        long start = System.nanoTime();
        try (Scope ignored = span.makeCurrent()) {
            return work.run();
        } catch (Exception e) {
            span.recordException(e);
            span.setStatus(StatusCode.ERROR, String.valueOf(e.getMessage()));
            throw e;
        } finally {
            long nanos = System.nanoTime() - start;
            metrics.stageTimer(stage).record(nanos, TimeUnit.NANOSECONDS);
            span.end();
            if (log.isInfoEnabled()) {
                log.info("этап {} ({}): {} мс", stage, what, String.format("%.1f", nanos / 1_000_000.0));
            }
        }
    }
}
