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
import java.util.concurrent.ThreadPoolExecutor;

// Свои метрики парсера (шаг 1 итогового по производительности).
// В Prometheus они видны как vacancy_parse_duration_seconds, vacancy_parse_result_total,
// vacancy_collect_duration_seconds, vacancy_db_saved_total, vacancy_db_rows и executor_* для пула.
@Component
public class ParserMetrics {

    private final MeterRegistry registry;
    private final Counter parseSuccess;
    private final Counter parseError;
    private final Counter parseCancelled;
    private final Counter savedToDb;

    public ParserMetrics(MeterRegistry registry, VacancyRepository repository, ThreadPoolExecutor vacancyExecutor) {
        this.registry = registry;

        // успешные и ошибочные парсинги - один счетчик с тегом result, так их удобно сравнивать на одном графике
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

        // сколько записей сохранили в базу за все время
        this.savedToDb = Counter.builder("vacancy.db.saved")
                .description("Сколько вакансий сохранено в базу")
                .register(registry);

        // сколько строк в таблице vacancies прямо сейчас (Prometheus спрашивает раз в 5 секунд)
        Gauge.builder("vacancy.db.rows", repository, VacancyRepository::count)
                .description("Строк в таблице vacancies")
                .register(registry);

        // размер пула, активные потоки, очередь, выполненные задачи
        new ExecutorServiceMetrics(vacancyExecutor, "vacancyPool", Tags.empty()).bindTo(registry);
    }

    // время разбора одной вакансии в потоке пула; source - hh.ru или пример
    public Timer parseTimer(String source) {
        return Timer.builder("vacancy.parse.duration")
                .description("Время загрузки и разбора одной вакансии")
                .tag("source", source)
                .publishPercentileHistogram()
                .minimumExpectedValue(Duration.ofMillis(1))
                .maximumExpectedValue(Duration.ofSeconds(30))
                .register(registry);
    }

    // время всего запуска сбора: от раздачи задач пулу до сохранения в базу
    public Timer collectTimer(String trigger) {
        return Timer.builder("vacancy.collect.duration")
                .description("Время одного запуска сбора целиком")
                .tag("trigger", trigger)
                .publishPercentileHistogram()
                .minimumExpectedValue(Duration.ofMillis(1))
                .maximumExpectedValue(Duration.ofSeconds(60))
                .register(registry);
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
