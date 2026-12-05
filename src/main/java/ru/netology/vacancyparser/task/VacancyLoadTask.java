package ru.netology.vacancyparser.task;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.netology.vacancyparser.client.HhClient;
import ru.netology.vacancyparser.client.HhPageParser;
import ru.netology.vacancyparser.client.SampleVacancies;
import ru.netology.vacancyparser.metrics.ParserMetrics;
import ru.netology.vacancyparser.model.ParseStatus;
import ru.netology.vacancyparser.model.ParseTask;
import ru.netology.vacancyparser.model.Vacancy;
import ru.netology.vacancyparser.repository.ParseTaskRepository;

import io.micrometer.core.instrument.Timer;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;

// Загрузка одной вакансии в потоке пула.
// Callable, потому что задача возвращает результат - готовую Vacancy.
public class VacancyLoadTask implements Callable<Vacancy> {

    private static final Logger log = LoggerFactory.getLogger(VacancyLoadTask.class);

    private final ParseTask parseTask;
    private final HhClient hhClient;
    private final HhPageParser parser;
    private final SampleVacancies samples;
    private final ParseTaskRepository taskRepository;
    // общая для всех задач одного запуска: какой поток сколько вакансий загрузил
    private final ConcurrentHashMap<String, Integer> loadedByThread;
    private final ParserMetrics metrics;

    public VacancyLoadTask(ParseTask parseTask,
                           HhClient hhClient,
                           HhPageParser parser,
                           SampleVacancies samples,
                           ParseTaskRepository taskRepository,
                           ConcurrentHashMap<String, Integer> loadedByThread,
                           ParserMetrics metrics) {
        this.parseTask = parseTask;
        this.hhClient = hhClient;
        this.parser = parser;
        this.samples = samples;
        this.taskRepository = taskRepository;
        this.loadedByThread = loadedByThread;
        this.metrics = metrics;
    }

    @Override
    public Vacancy call() throws Exception {
        String worker = Thread.currentThread().getName();
        String vacancyId = parseTask.getVacancyId();

        parseTask.setStatus(ParseStatus.IN_PROGRESS);
        parseTask.setWorker(worker);
        taskRepository.save(parseTask);
        log.info("[{}] задача #{} (вакансия {}): {}", worker, parseTask.getId(), vacancyId, ParseStatus.IN_PROGRESS);

        Vacancy vacancy = load(vacancyId);
        vacancy.setCollectedBy(worker);
        vacancy.setCollectedAt(LocalDateTime.now());
        loadedByThread.merge(worker, 1, Integer::sum);
        return vacancy;
    }

    // время меряем и для удачных, и для упавших разборов: Timer.Sample останавливаем в finally
    private Vacancy load(String vacancyId) throws Exception {
        // вакансии-примеры есть только локально, на hh.ru за ними не ходим
        Optional<Vacancy> sample = samples.findById(vacancyId);
        String source = sample.isPresent() ? "sample" : "hh.ru";
        Timer.Sample timer = Timer.start();
        try {
            if (sample.isPresent()) {
                return sample.get();
            }
            String html = hhClient.loadVacancyPage(vacancyId);
            return parser.parseVacancy(vacancyId, html);
        } finally {
            timer.stop(metrics.parseTimer(source));
        }
    }

    public ParseTask getParseTask() {
        return parseTask;
    }
}
