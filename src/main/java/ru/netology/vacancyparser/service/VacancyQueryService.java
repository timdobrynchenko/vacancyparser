package ru.netology.vacancyparser.service;

import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Order;
import jakarta.persistence.criteria.Predicate;
import org.hibernate.query.criteria.HibernateCriteriaBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.netology.vacancyparser.model.AnswerPage;
import ru.netology.vacancyparser.model.Vacancy;
import ru.netology.vacancyparser.repository.VacancyRepository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

// Фильтр, сортировка и страницы для /answer
@Service
@Transactional(readOnly = true)
public class VacancyQueryService {

    private final VacancyRepository repository;
    private final boolean optimized;

    public VacancyQueryService(VacancyRepository repository,
                               @Value("${perf.optimized:true}") boolean optimized) {
        this.repository = repository;
        this.optimized = optimized;
    }

    public AnswerPage answer(String city, String company, Integer minSalary, String text,
                             String sort, String order, int page, int size) {
        if (optimized) {
            return answerFromDb(city, company, minSalary, text, sort, order, page, size);
        }
        return answerInMemory(city, company, minSalary, text, sort, order, page, size);
    }

    // после: фильтрует и сортирует база
    AnswerPage answerFromDb(String city, String company, Integer minSalary, String text,
                            String sort, String order, int page, int size) {
        boolean desc = "desc".equalsIgnoreCase(order);
        Specification<Vacancy> spec = (root, query, cb) -> {
            List<Predicate> where = new ArrayList<>();
            if (city != null && !city.isBlank()) {
                where.add(cb.equal(root.get("city"), city.trim()));
            }
            if (company != null && !company.isBlank()) {
                where.add(cb.like(cb.lower(root.get("company")), "%" + company.trim().toLowerCase() + "%"));
            }
            if (minSalary != null) {
                // верхняя граница, а если ее нет - нижняя
                Expression<Integer> salary = cb.coalesce(root.get("salaryTo"), root.get("salaryFrom"));
                where.add(cb.greaterThanOrEqualTo(salary, minSalary));
            }
            if (text != null && !text.isBlank()) {
                String pattern = "%" + text.trim().toLowerCase() + "%";
                where.add(cb.or(cb.like(cb.lower(root.get("title")), pattern),
                        cb.like(cb.lower(root.get("skills")), pattern)));
            }
            // запросу COUNT сортировка не нужна
            if (query.getResultType() != Long.class) {
                query.orderBy(orderBy((HibernateCriteriaBuilder) cb, root, sort, desc));
            }
            return cb.and(where.toArray(new Predicate[0]));
        };
        Page<Vacancy> result = repository.findAll(spec, PageRequest.of(page, size));
        return new AnswerPage(result.getTotalElements(), page, size, sort, order, result.getContent());
    }

    private List<Order> orderBy(HibernateCriteriaBuilder cb, jakarta.persistence.criteria.Root<Vacancy> root,
                                String sort, boolean desc) {
        Expression<?> key;
        if ("salary".equalsIgnoreCase(sort)) {
            key = cb.coalesce(root.get("salaryFrom"), root.get("salaryTo"));
        } else if ("title".equalsIgnoreCase(sort)) {
            key = cb.lower(root.get("title"));
        } else if ("company".equalsIgnoreCase(sort)) {
            key = cb.lower(root.get("company"));
        } else {
            key = root.get("publishedAt");
        }
        // false - вакансии без значения в конце
        Order main = desc ? cb.desc(key, false) : cb.asc(key, false);
        return List.of(main, cb.asc(root.get("id")));
    }

    // до: загружаем все вакансии и фильтруем в памяти
    AnswerPage answerInMemory(String city, String company, Integer minSalary, String text,
                              String sort, String order, int page, int size) {
        List<Vacancy> all = repository.findAll();

        java.util.function.Predicate<Vacancy> filter = vacancy -> contains(vacancy.getCity(), city)
                && contains(vacancy.getCompany(), company)
                && salaryAtLeast(vacancy, minSalary)
                && (contains(vacancy.getTitle(), text) || contains(vacancy.getSkills(), text));

        boolean desc = "desc".equalsIgnoreCase(order);

        long total = all.parallelStream().filter(filter).count();

        List<Vacancy> items = all.parallelStream()
                .filter(filter)
                .sorted(comparator(sort, desc))
                .skip((long) page * size)
                .limit(size)
                .toList();

        return new AnswerPage(total, page, size, sort, order, items);
    }

    // вакансии без значения в конце
    private Comparator<Vacancy> comparator(String sort, boolean desc) {
        if ("salary".equalsIgnoreCase(sort)) {
            Comparator<Integer> bySalary = Comparator.naturalOrder();
            if (desc) {
                bySalary = bySalary.reversed();
            }
            return Comparator.comparing(Vacancy::salaryForSort, Comparator.nullsLast(bySalary));
        }
        if ("title".equalsIgnoreCase(sort) || "company".equalsIgnoreCase(sort)) {
            Comparator<String> byText = String.CASE_INSENSITIVE_ORDER;
            if (desc) {
                byText = byText.reversed();
            }
            if ("title".equalsIgnoreCase(sort)) {
                return Comparator.comparing(Vacancy::getTitle, Comparator.nullsLast(byText));
            }
            return Comparator.comparing(Vacancy::getCompany, Comparator.nullsLast(byText));
        }
        Comparator<LocalDateTime> byDate = Comparator.naturalOrder();
        if (desc) {
            byDate = byDate.reversed();
        }
        return Comparator.comparing(Vacancy::getPublishedAt, Comparator.nullsLast(byDate));
    }

    private boolean contains(String value, String part) {
        if (part == null || part.isBlank()) {
            return true;
        }
        if (value == null) {
            return false;
        }
        return value.toLowerCase().contains(part.toLowerCase());
    }

    // вакансия до 200 000 подходит под minSalary=150000
    private boolean salaryAtLeast(Vacancy vacancy, Integer minSalary) {
        if (minSalary == null) {
            return true;
        }
        Integer salary = vacancy.getSalaryTo();
        if (salary == null) {
            salary = vacancy.getSalaryFrom();
        }
        if (salary == null) {
            return false;
        }
        return salary >= minSalary;
    }
}
