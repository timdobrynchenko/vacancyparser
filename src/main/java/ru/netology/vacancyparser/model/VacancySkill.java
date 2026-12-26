package ru.netology.vacancyparser.model;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;

// Один навык одной вакансии: Java, Spring Boot, Docker
@Entity
@Table(name = "vacancy_skills", indexes = {
        @Index(name = "idx_vacancy_skills_vacancy", columnList = "vacancy_id"),
        @Index(name = "idx_vacancy_skills_name", columnList = "name")
})
public class VacancySkill {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "vacancy_skills_seq")
    @SequenceGenerator(name = "vacancy_skills_seq", sequenceName = "vacancy_skills_seq", allocationSize = 50)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "vacancy_id")
    private Vacancy vacancy;

    private String name;

    public VacancySkill() {
    }

    public VacancySkill(Vacancy vacancy, String name) {
        this.vacancy = vacancy;
        this.name = name;
    }

    public Long getId() {
        return id;
    }

    public Vacancy getVacancy() {
        return vacancy;
    }

    public String getName() {
        return name;
    }
}
