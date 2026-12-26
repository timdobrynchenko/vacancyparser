package ru.netology.vacancyparser.service;

import io.micrometer.core.instrument.Timer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import ru.netology.vacancyparser.client.HhClient;
import ru.netology.vacancyparser.client.HhPageParser;
import ru.netology.vacancyparser.client.SampleVacancies;
import ru.netology.vacancyparser.client.SamplePages;
import ru.netology.vacancyparser.metrics.ParserMetrics;
import ru.netology.vacancyparser.model.Vacancy;
import ru.netology.vacancyparser.tracing.Stages;

import java.util.Optional;

// Скачивает страницу вакансии (load) и разбирает ее (parse)
@Component
public class VacancyPipeline {

    private final HhClient hhClient;
    private final HhPageParser parser;
    private final SampleVacancies samples;
    private final SamplePages samplePages;
    private final ParserMetrics metrics;
    private final Stages stages;
    // пауза вместо скачивания, когда работаем на примерах
    private final long offlineLatencyMs;

    public VacancyPipeline(HhClient hhClient,
                           HhPageParser parser,
                           SampleVacancies samples,
                           SamplePages samplePages,
                           ParserMetrics metrics,
                           Stages stages,
                           @Value("${hh.offline-latency-ms:0}") long offlineLatencyMs) {
        this.hhClient = hhClient;
        this.parser = parser;
        this.samples = samples;
        this.samplePages = samplePages;
        this.metrics = metrics;
        this.stages = stages;
        this.offlineLatencyMs = offlineLatencyMs;
    }

    public Vacancy loadAndParse(String vacancyId) throws Exception {
        Optional<Vacancy> sample = samples.findById(vacancyId);
        String source = sample.isPresent() ? "sample" : "hh.ru";
        Timer.Sample timer = Timer.start();
        try {
            String html = stages.run("load", vacancyId, () -> {
                if (sample.isPresent()) {
                    return samplePage(sample.get());
                }
                return hhClient.loadVacancyPage(vacancyId);
            });
            Vacancy vacancy = stages.run("parse", vacancyId, () -> parser.parseVacancy(vacancyId, html));
            if (sample.isPresent()) {
                vacancy.setSource(sample.get().getSource());
                vacancy.setUrl(sample.get().getUrl());
            }
            return vacancy;
        } finally {
            timer.stop(metrics.parseTimer(source));
        }
    }

    private String samplePage(Vacancy sample) throws InterruptedException {
        if (offlineLatencyMs > 0) {
            Thread.sleep(offlineLatencyMs);
        }
        return samplePages.render(sample);
    }
}
