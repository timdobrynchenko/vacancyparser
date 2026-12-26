package ru.netology.vacancyparser.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import ru.netology.vacancyparser.model.CollectReport;
import ru.netology.vacancyparser.model.CollectRequest;
import ru.netology.vacancyparser.model.CollectorStatus;
import ru.netology.vacancyparser.model.ParseStatus;
import ru.netology.vacancyparser.model.ParseTask;
import ru.netology.vacancyparser.model.SearchRequest;
import ru.netology.vacancyparser.repository.ParseTaskRepository;
import ru.netology.vacancyparser.service.VacancyCollectorService;

import java.util.List;

// Сбор вакансий: запуск, задачи на загрузку и их статусы
@RestController
public class IngestionController {

    private final VacancyCollectorService collector;
    private final ParseTaskRepository taskRepository;

    public IngestionController(VacancyCollectorService collector, ParseTaskRepository taskRepository) {
        this.collector = collector;
        this.taskRepository = taskRepository;
    }

    // Собрать вакансии по ссылкам: {"urls": ["https://hh.ru/vacancy/136231014"]}
    @PostMapping("/api/vacancies/collect")
    public CollectReport collect(@RequestBody CollectRequest request) {
        if (request.urls() == null || request.urls().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "нужен непустой список urls");
        }
        if (request.urls().size() > 50) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "не больше 50 ссылок за раз");
        }
        return collector.collectByUrls(request.urls(), "запрос");
    }

    // Собрать первые limit вакансий из поиска hh.ru: {"text": "java", "area": 2, "limit": 10}
    @PostMapping("/api/vacancies/search")
    public CollectReport search(@RequestBody SearchRequest request) {
        if (request.text() == null || request.text().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "нужен текст поиска text");
        }
        int area = 113; // вся Россия
        if (request.area() != null) {
            area = request.area();
        }
        int limit = 10;
        if (request.limit() != null) {
            limit = Math.max(1, Math.min(request.limit(), 50));
        }
        return collector.collectBySearch(request.text(), area, limit, "запрос");
    }

    // Последние 50 задач, можно отфильтровать по статусу: /api/tasks?status=ERROR
    @GetMapping("/api/tasks")
    public List<ParseTask> tasks(@RequestParam(required = false) ParseStatus status) {
        if (status == null) {
            return taskRepository.findTop50ByOrderByIdDesc();
        }
        return taskRepository.findTop50ByStatusOrderByIdDesc(status);
    }

    @GetMapping("/api/status")
    public CollectorStatus status() {
        return collector.status();
    }
}
