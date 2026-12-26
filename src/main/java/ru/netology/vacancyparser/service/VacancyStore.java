package ru.netology.vacancyparser.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.netology.vacancyparser.model.ParseTask;
import ru.netology.vacancyparser.model.Vacancy;
import ru.netology.vacancyparser.model.VacancySkill;
import ru.netology.vacancyparser.repository.ParseTaskRepository;
import ru.netology.vacancyparser.repository.VacancyRepository;
import ru.netology.vacancyparser.repository.VacancySkillRepository;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

// Сохраняет результаты сбора в базу
@Service
public class VacancyStore {

    private final VacancyRepository vacancyRepository;
    private final VacancySkillRepository skillRepository;
    private final ParseTaskRepository taskRepository;
    private final boolean optimized;

    public VacancyStore(VacancyRepository vacancyRepository,
                        VacancySkillRepository skillRepository,
                        ParseTaskRepository taskRepository,
                        @Value("${perf.optimized:true}") boolean optimized) {
        this.vacancyRepository = vacancyRepository;
        this.skillRepository = skillRepository;
        this.taskRepository = taskRepository;
        this.optimized = optimized;
    }

    // либо сохранится все, либо ничего
    @Transactional
    public void saveResults(List<Vacancy> vacancies, List<ParseTask> tasks) {
        saveVacancies(vacancies);
        if (optimized && !tasks.isEmpty()) {
            // все задачи одним SELECT
            List<Long> taskIds = new ArrayList<>(tasks.size());
            for (ParseTask task : tasks) {
                taskIds.add(task.getId());
            }
            taskRepository.findAllById(taskIds);
        }
        taskRepository.saveAll(tasks);
    }

    @Transactional
    public void saveVacancies(List<Vacancy> vacancies) {
        if (vacancies.isEmpty()) {
            return;
        }
        List<String> ids = new ArrayList<>(vacancies.size());
        for (Vacancy vacancy : vacancies) {
            ids.add(vacancy.getId());
        }
        if (optimized) {
            // какие вакансии уже есть в базе
            Set<String> existing = new HashSet<>();
            for (Vacancy found : vacancyRepository.findAllById(ids)) {
                existing.add(found.getId());
            }
            for (Vacancy vacancy : vacancies) {
                if (!existing.contains(vacancy.getId())) {
                    vacancy.markNew();
                }
            }
        }
        List<Vacancy> saved = vacancyRepository.saveAll(vacancies);

        // удаляем старые навыки и пишем заново
        skillRepository.deleteByVacancyIds(ids);

        List<VacancySkill> skills = new ArrayList<>();
        for (Vacancy vacancy : saved) {
            for (String name : splitSkills(vacancy.getSkills())) {
                skills.add(new VacancySkill(vacancy, name));
            }
        }
        skillRepository.saveAll(skills);
    }

    // "Java, Spring Boot, Docker" -> [Java, Spring Boot, Docker]
    static Set<String> splitSkills(String skills) {
        Set<String> result = new LinkedHashSet<>();
        if (skills == null || skills.isBlank()) {
            return result;
        }
        for (String part : skills.split(",")) {
            String name = part.trim();
            if (!name.isEmpty()) {
                result.add(name);
            }
        }
        return result;
    }
}
