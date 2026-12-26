package ru.netology.vacancyparser.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.support.TransactionTemplate;
import ru.netology.vacancyparser.model.AnswerPage;
import ru.netology.vacancyparser.model.SkillStats;
import ru.netology.vacancyparser.model.Vacancy;
import ru.netology.vacancyparser.repository.VacancyRepository;

import java.util.List;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

// До и после оптимизации ответы должны быть одинаковыми
@SpringBootTest(properties = {"collector.schedule.enabled=false", "otel.sdk.disabled=true",
        "hh.offline=true", "load.seed-vacancies=1000"})
class PerfModesTest {

    @Autowired
    VacancyQueryService queryService;

    @Autowired
    VacancyRepository repository;

    @Autowired
    TransactionTemplate transactions;

    @Test
    void answerFromDbMatchesInMemory() {
        String[][] cases = {
                // city, company, minSalary, text, sort, order
                {null, null, null, null, "date", "desc"},
                {"Москва", null, null, null, "date", "desc"},
                {"Москва", null, "150000", null, "salary", "desc"},
                {"Казань", "Яндекс", null, null, "date", "asc"},
                {null, null, null, "java", "salary", "asc"},
                {"Новосибирск", null, "200000", "spring", "date", "desc"},
        };
        for (String[] c : cases) {
            Integer minSalary = c[2] == null ? null : Integer.valueOf(c[2]);
            for (int page = 0; page < 3; page++) {
                AnswerPage memory = queryService.answerInMemory(c[0], c[1], minSalary, c[3], c[4], c[5], page, 20);
                AnswerPage db = queryService.answerFromDb(c[0], c[1], minSalary, c[3], c[4], c[5], page, 20);
                String label = String.join(",", Objects.toString(c[0]), Objects.toString(c[1]),
                        Objects.toString(c[2]), Objects.toString(c[3]), c[4], c[5]) + " page " + page;
                assertEquals(memory.total(), db.total(), label);
                // сравниваем только то поле, по которому сортируем
                assertEquals(keys(memory.items(), c[4]), keys(db.items(), c[4]), label);
            }
        }
    }

    @Test
    void skillStatsSameInBothModes() {
        SkillStatsService naive = new SkillStatsService(repository, false);
        SkillStatsService joinFetch = new SkillStatsService(repository, true);
        SkillStats before = transactions.execute(status -> naive.topSkills("Москва", 10));
        SkillStats after = transactions.execute(status -> joinFetch.topSkills("Москва", 10));
        assertTrue(before.vacanciesScanned() > 100);
        assertEquals(before.vacanciesScanned(), after.vacanciesScanned());
        assertEquals(before.top(), after.top());
        assertTrue(before.mode().startsWith("N+1"));
    }

    private List<Object> keys(List<Vacancy> items, String sort) {
        if ("salary".equals(sort)) {
            return items.stream().map(v -> (Object) v.salaryForSort()).toList();
        }
        return items.stream().map(v -> (Object) v.getPublishedAt()).toList();
    }
}
