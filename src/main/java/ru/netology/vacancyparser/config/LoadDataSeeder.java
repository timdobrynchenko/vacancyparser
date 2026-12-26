package ru.netology.vacancyparser.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import ru.netology.vacancyparser.model.Vacancy;
import ru.netology.vacancyparser.service.VacancyStore;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

// Для нагрузочного теста кладет в базу сгенерированные вакансии (профиль load, 5000 штук).
@Component
@ConditionalOnProperty(name = "load.seed-vacancies")
public class LoadDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(LoadDataSeeder.class);

    private static final String[] TITLES = {"Java-разработчик", "Senior Java Developer", "Backend-разработчик",
            "Kotlin-разработчик", "Python-разработчик", "QA Automation", "DevOps-инженер", "Аналитик данных"};
    private static final String[] COMPANIES = {"Сбер", "Т-Банк", "Яндекс", "Ozon", "VK", "Авито", "Kaspersky", "X5 Tech"};
    private static final String[] CITIES = {"Москва", "Санкт-Петербург", "Казань", "Новосибирск", "Екатеринбург"};
    private static final String[] SKILLS = {"Java, Spring Boot, PostgreSQL", "Java, Kafka, Redis", "Kotlin, Spring, Docker",
            "Python, Django", "Java, Hibernate, SQL", "Selenium, JUnit, Java", "Kubernetes, Docker, Linux"};

    private final VacancyStore store;
    private final int count;

    public LoadDataSeeder(VacancyStore store, @Value("${load.seed-vacancies}") int count) {
        this.store = store;
        this.count = count;
    }

    @Override
    public void run(ApplicationArguments args) {
        Random random = new Random(42); // данные одинаковые при каждом запуске
        List<Vacancy> batch = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            Vacancy vacancy = new Vacancy();
            vacancy.setId(String.valueOf(800_000_000 + i));
            vacancy.setTitle(TITLES[random.nextInt(TITLES.length)]);
            vacancy.setCompany(COMPANIES[random.nextInt(COMPANIES.length)]);
            vacancy.setCity(CITIES[random.nextInt(CITIES.length)]);
            if (random.nextInt(4) > 0) {
                int from = 80_000 + random.nextInt(40) * 10_000;
                vacancy.setSalaryFrom(from);
                vacancy.setSalaryTo(from + 50_000);
                vacancy.setCurrency("RUR");
            }
            vacancy.setSkills(SKILLS[random.nextInt(SKILLS.length)]);
            vacancy.setPublishedAt(LocalDateTime.now().minusHours(random.nextInt(24 * 30)));
            vacancy.setSource("сгенерировано для нагрузочного теста");
            vacancy.setCollectedAt(LocalDateTime.now());
            vacancy.setCollectedBy("seeder");
            batch.add(vacancy);
            if (batch.size() == 500) {
                store.saveVacancies(batch);
                batch.clear();
            }
        }
        store.saveVacancies(batch);
        log.warn("Для нагрузочного теста в базу добавлено {} вакансий (навыки - отдельной таблицей)", count);
    }
}
