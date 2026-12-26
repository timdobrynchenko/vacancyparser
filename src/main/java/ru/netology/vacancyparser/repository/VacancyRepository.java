package ru.netology.vacancyparser.repository;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import ru.netology.vacancyparser.model.Vacancy;

import java.util.List;

public interface VacancyRepository extends JpaRepository<Vacancy, String>, JpaSpecificationExecutor<Vacancy> {

    List<Vacancy> findByCity(String city);

    // вакансии сразу с навыками, одним запросом
    @EntityGraph(attributePaths = "skillList")
    List<Vacancy> findWithSkillsByCity(String city);
}
