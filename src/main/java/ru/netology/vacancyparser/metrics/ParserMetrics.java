package ru.netology.vacancyparser.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Tags;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.binder.jvm.ExecutorServiceMetrics;
import org.springframework.stereotype.Component;
import ru.netology.vacancyparser.repository.VacancyRepository;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadPoolExecutor;

// Свои метрики парсера для Prometheus и Grafana
@Component
public class ParserMetrics {

    private final MeterRegistry registry;
    private final Map<String, Timer> parseTimers = new ConcurrentHashMap<>();
    private final Map<String, Timer> collectTimers = new ConcurrentHashMap<>();
    private final Map<String, Timer> stageTimers = new ConcurrentHashMap<>();
    private final Counter parseSuccess;
    private final Counter parseError;
    private final Counter parseCancelled;
    private final Counter savedToDb;

    public ParserMetrics(MeterRegistry registry, VacancyRepository repository, ThreadPoolExecutor vacancyExecutor) {
        this.registry = registry;

        this.parseSuccess = Counter.builder("vacancy.parse.result")
                .description("Сколько вакансий разобрано, по результату")
                .tag("result", "success")
                .register(registry);
        this.parseError = Counter.builder("vacancy.parse.result")
                .description("Сколько вакансий разобрано, по результату")
                .tag("result", "error")
                .register(registry);
        this.parseCancelled = Counter.builder("vacancy.parse.result")
                .description("Сколько вакансий разобрано, по результату")
                .tag("result", "cancelled")
                .register(registry);

        this.savedToDb = Counter.builder("vacancy.db.saved")
                .description("Сколько вакансий сохранено в базу")
                .register(registry);

        Gauge.builder("vacancy.db.rows", repository, VacancyRepository::count)
                .description("Строк в таблице vacancies")
                .register(registry);

        new ExecutorServiceMetrics(vacancyExecutor, "vacancyPool", Tags.empty()).bindTo(registry);
    }

    // source - hh.ru или sample (пример)
    public Timer parseTimer(String source) {
        return parseTimers.computeIfAbsent(source, key -> Timer.builder("vacancy.parse.duration")
                .description("Время загрузки и разбора одной вакансии")
                .tag("source", key)
                .publishPercentileHistogram()
                .minimumExpectedValue(Duration.ofMillis(1))
                .maximumExpectedValue(Duration.ofSeconds(30))
                .register(registry));
    }

    // stage: load - загрузка страницы, parse - разбор HTML, save - запись в базу
    public Timer stageTimer(String stage) {
        return stageTimers.computeIfAbsent(stage, key -> Timer.builder("vacancy.stage.duration")
                .description("Время этапа парсинга: load, parse, save")
                .tag("stage", key)
                .publishPercentileHistogram()
                .minimumExpectedValue(Duration.ofNanos(100_000))
                .maximumExpectedValue(Duration.ofSeconds(30))
                .register(registry));
    }

    // от раздачи задач пулу до сохранения в базу
    public Timer collectTimer(String trigger) {
        return collectTimers.computeIfAbsent(trigger, key -> Timer.builder("vacancy.collect.duration")
                .description("Время одного запуска сбора целиком")
                .tag("trigger", key)
                .publishPercentileHistogram()
                .minimumExpectedValue(Duration.ofMillis(1))
                .maximumExpectedValue(Duration.ofSeconds(60))
                .register(registry));
    }

    public void parseSuccess() {
        parseSuccess.increment();
    }

    public void parseError() {
        parseError.increment();
    }

    public void parseCancelled() {
        parseCancelled.increment();
    }

    public void savedToDb(int count) {
        savedToDb.increment(count);
    }
}
