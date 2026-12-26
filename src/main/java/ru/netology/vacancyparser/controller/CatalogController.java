package ru.netology.vacancyparser.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import ru.netology.vacancyparser.model.AnswerPage;
import ru.netology.vacancyparser.model.SkillStats;
import ru.netology.vacancyparser.model.Vacancy;
import ru.netology.vacancyparser.repository.VacancyRepository;
import ru.netology.vacancyparser.service.SkillStatsService;
import ru.netology.vacancyparser.service.VacancyQueryService;

// Каталог вакансий: поиск, карточка вакансии и статистика по навыкам
@RestController
public class CatalogController {

    private final VacancyQueryService queryService;
    private final VacancyRepository repository;
    private final SkillStatsService skillStats;

    public CatalogController(VacancyQueryService queryService,
                             VacancyRepository repository,
                             SkillStatsService skillStats) {
        this.queryService = queryService;
        this.repository = repository;
        this.skillStats = skillStats;
    }

    // пример: /answer?city=Санкт-Петербург&minSalary=150000&sort=salary&order=desc&page=0&size=5
    @GetMapping("/answer")
    public AnswerPage answer(@RequestParam(required = false) String city,
                             @RequestParam(required = false) String company,
                             @RequestParam(required = false) Integer minSalary,
                             @RequestParam(required = false) String text,
                             @RequestParam(defaultValue = "date") String sort,
                             @RequestParam(defaultValue = "desc") String order,
                             @RequestParam(defaultValue = "0") int page,
                             @RequestParam(defaultValue = "10") int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "page >= 0, size от 1 до 100");
        }
        return queryService.answer(city, company, minSalary, text, sort, order, page, size);
    }

    @GetMapping("/answer/{id}")
    public Vacancy one(@PathVariable String id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "вакансии " + id + " нет в базе"));
    }

    // пример: /api/stats/skills?city=Москва&limit=10
    @GetMapping("/api/stats/skills")
    public SkillStats skills(@RequestParam String city, @RequestParam(defaultValue = "10") int limit) {
        if (city.isBlank() || limit < 1 || limit > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "нужен город city и limit от 1 до 100");
        }
        return skillStats.topSkills(city.trim(), limit);
    }
}
