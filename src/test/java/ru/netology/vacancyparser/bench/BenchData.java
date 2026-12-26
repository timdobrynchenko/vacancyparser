package ru.netology.vacancyparser.bench;

import ru.netology.vacancyparser.client.SamplePages;
import ru.netology.vacancyparser.client.SampleVacancies;
import ru.netology.vacancyparser.model.Vacancy;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

// Общие данные для бенчмарков: страницы вакансий и список вакансий для поиска
final class BenchData {

    static final JsonMapper JSON = JsonMapper.builder().build();

    record Page(String id, String html) {
    }

    private BenchData() {
    }

    static List<Page> pages(int count) throws IOException {
        SampleVacancies samples = new SampleVacancies(JSON);
        SamplePages renderer = new SamplePages(JSON);
        List<Vacancy> base = new ArrayList<>();
        for (String id : samples.searchIds("", Integer.MAX_VALUE)) {
            base.add(samples.findById(id).orElseThrow());
        }
        List<Page> pages = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            Vacancy vacancy = base.get(i % base.size());
            String id = String.valueOf(700_000_000 + i);
            vacancy.setId(id);
            pages.add(new Page(id, renderer.render(vacancy)));
        }
        return pages;
    }

    static List<Vacancy> vacancies(int count) {
        String[] titles = {"Java-разработчик", "Senior Java Developer", "Backend-разработчик",
                "Kotlin-разработчик", "Python-разработчик", "QA Automation", "DevOps-инженер", "Аналитик данных"};
        String[] skills = {"Java, Spring Boot, PostgreSQL", "Java, Kafka, Redis", "Kotlin, Spring, Docker",
                "Python, Django", "Java, Hibernate, SQL", "Selenium, JUnit, Java", "Kubernetes, Docker, Linux"};
        Random random = new Random(42);
        List<Vacancy> result = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            Vacancy vacancy = new Vacancy();
            vacancy.setId(String.valueOf(800_000_000 + i));
            vacancy.setTitle(titles[random.nextInt(titles.length)]);
            vacancy.setSkills(skills[random.nextInt(skills.length)]);
            vacancy.setPublishedAt(LocalDateTime.now().minusHours(random.nextInt(720)));
            result.add(vacancy);
        }
        return result;
    }
}
