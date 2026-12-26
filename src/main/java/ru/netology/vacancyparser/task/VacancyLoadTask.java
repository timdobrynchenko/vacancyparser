package ru.netology.vacancyparser.task;

import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.StatusCode;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.context.Scope;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.netology.vacancyparser.model.ParseStatus;
import ru.netology.vacancyparser.model.ParseTask;
import ru.netology.vacancyparser.model.Vacancy;
import ru.netology.vacancyparser.repository.ParseTaskRepository;
import ru.netology.vacancyparser.service.VacancyPipeline;

import java.time.LocalDateTime;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;

// Загрузка одной вакансии в потоке пула.
// Callable, потому что задача возвращает результат - готовую Vacancy.
public class VacancyLoadTask implements Callable<Vacancy> {

    private static final Logger log = LoggerFactory.getLogger(VacancyLoadTask.class);

    private final ParseTask parseTask;
    private final VacancyPipeline pipeline;
    private final ParseTaskRepository taskRepository;
    // сколько вакансий загрузил каждый поток
    private final ConcurrentHashMap<String, Integer> loadedByThread;
    private final Tracer tracer;
    private final boolean optimized;

    public VacancyLoadTask(ParseTask parseTask,
                           VacancyPipeline pipeline,
                           ParseTaskRepository taskRepository,
                           ConcurrentHashMap<String, Integer> loadedByThread,
                           Tracer tracer,
                           boolean optimized) {
        this.parseTask = parseTask;
        this.pipeline = pipeline;
        this.taskRepository = taskRepository;
        this.loadedByThread = loadedByThread;
        this.tracer = tracer;
        this.optimized = optimized;
    }

    @Override
    public Vacancy call() throws Exception {
        String worker = Thread.currentThread().getName();
        String vacancyId = parseTask.getVacancyId();

        Span span = tracer.spanBuilder("vacancy.task")
                .setAttribute("vacancy.id", vacancyId)
                .setAttribute("thread.name", worker)
                .startSpan();
        try (Scope ignored = span.makeCurrent()) {
            parseTask.setStatus(ParseStatus.IN_PROGRESS);
            parseTask.setWorker(worker);
            if (optimized) {
                taskRepository.updateStatus(parseTask.getId(), ParseStatus.IN_PROGRESS, worker);
            } else {
                taskRepository.save(parseTask);
            }
            log.info("[{}] задача #{} (вакансия {}): {}", worker, parseTask.getId(), vacancyId, ParseStatus.IN_PROGRESS);

            Vacancy vacancy = pipeline.loadAndParse(vacancyId);
            vacancy.setCollectedBy(worker);
            vacancy.setCollectedAt(LocalDateTime.now());
            loadedByThread.merge(worker, 1, Integer::sum);
            return vacancy;
        } catch (Exception e) {
            span.recordException(e);
            span.setStatus(StatusCode.ERROR, String.valueOf(e.getMessage()));
            throw e;
        } finally {
            span.end();
        }
    }

    public ParseTask getParseTask() {
        return parseTask;
    }
}
