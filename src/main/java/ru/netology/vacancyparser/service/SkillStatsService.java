package ru.netology.vacancyparser.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.netology.vacancyparser.model.SkillCount;
import ru.netology.vacancyparser.model.SkillStats;
import ru.netology.vacancyparser.model.Vacancy;
import ru.netology.vacancyparser.model.VacancySkill;
import ru.netology.vacancyparser.repository.VacancyRepository;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Самые частые навыки в вакансиях города
@Service
public class SkillStatsService {

    private final VacancyRepository repository;
    private final boolean optimized;

    public SkillStatsService(VacancyRepository repository,
                             @Value("${perf.optimized:true}") boolean optimized) {
        this.repository = repository;
        this.optimized = optimized;
    }

    @Transactional(readOnly = true)
    public SkillStats topSkills(String city, int limit) {
        List<Vacancy> vacancies;
        String mode;
        if (optimized) {
            // после: один запрос
            vacancies = repository.findWithSkillsByCity(city);
            mode = "join fetch: 1 запрос";
        } else {
            // до: отдельный запрос за навыками каждой вакансии (N+1)
            vacancies = repository.findByCity(city);
            mode = "N+1: " + (vacancies.size() + 1) + " запросов";
        }

        Map<String, Long> counts = new HashMap<>();
        for (Vacancy vacancy : vacancies) {
            for (VacancySkill skill : vacancy.getSkillList()) {
                counts.merge(skill.getName(), 1L, Long::sum);
            }
        }

        List<SkillCount> top = new ArrayList<>(counts.size());
        counts.forEach((name, count) -> top.add(new SkillCount(name, count)));
        top.sort(Comparator.comparingLong(SkillCount::vacancies).reversed().thenComparing(SkillCount::skill));
        return new SkillStats(city, vacancies.size(), mode, top.subList(0, Math.min(limit, top.size())));
    }
}
