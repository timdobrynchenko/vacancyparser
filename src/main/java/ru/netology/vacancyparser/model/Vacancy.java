package ru.netology.vacancyparser.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import org.springframework.data.domain.Persistable;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

// Вакансия, как она хранится в базе
@Entity
@Table(name = "vacancies", indexes = {
        @Index(name = "idx_vacancies_city_published", columnList = "city, publishedAt"),
        @Index(name = "idx_vacancies_published", columnList = "publishedAt"),
        @Index(name = "idx_vacancies_salary_to", columnList = "salaryTo")
})
public class Vacancy implements Persistable<String> {

    // id с hh.ru, например 136231014
    @Id
    private String id;

    private String title;
    private String company;
    private String city;

    // любой границы может не быть, тогда null
    private Integer salaryFrom;
    private Integer salaryTo;
    private String currency;

    // как написано на hh.ru: от 150 000 до 200 000 ₽ за месяц, на руки
    private String salaryText;

    @Column(length = 1000)
    private String skills;

    @Column(length = 4000)
    private String requirements;

    private LocalDateTime publishedAt;
    private String url;

    // hh.ru или встроенный пример
    private String source;

    private LocalDateTime collectedAt;

    // какой поток загрузил, например vacancy-worker-3
    private String collectedBy;

    @JsonIgnore
    @OneToMany(mappedBy = "vacancy", fetch = FetchType.LAZY)
    private List<VacancySkill> skillList = new ArrayList<>();

    // true - вакансии еще нет в базе
    @Transient
    @JsonIgnore
    private boolean isNew;

    public Vacancy() {
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getCompany() {
        return company;
    }

    public void setCompany(String company) {
        this.company = company;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public Integer getSalaryFrom() {
        return salaryFrom;
    }

    public void setSalaryFrom(Integer salaryFrom) {
        this.salaryFrom = salaryFrom;
    }

    public Integer getSalaryTo() {
        return salaryTo;
    }

    public void setSalaryTo(Integer salaryTo) {
        this.salaryTo = salaryTo;
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public String getSalaryText() {
        return salaryText;
    }

    public void setSalaryText(String salaryText) {
        this.salaryText = salaryText;
    }

    public String getSkills() {
        return skills;
    }

    public void setSkills(String skills) {
        this.skills = skills;
    }

    public String getRequirements() {
        return requirements;
    }

    public void setRequirements(String requirements) {
        this.requirements = requirements;
    }

    public LocalDateTime getPublishedAt() {
        return publishedAt;
    }

    public void setPublishedAt(LocalDateTime publishedAt) {
        this.publishedAt = publishedAt;
    }

    public String getUrl() {
        return url;
    }

    public void setUrl(String url) {
        this.url = url;
    }

    public String getSource() {
        return source;
    }

    public void setSource(String source) {
        this.source = source;
    }

    public LocalDateTime getCollectedAt() {
        return collectedAt;
    }

    public void setCollectedAt(LocalDateTime collectedAt) {
        this.collectedAt = collectedAt;
    }

    public String getCollectedBy() {
        return collectedBy;
    }

    public void setCollectedBy(String collectedBy) {
        this.collectedBy = collectedBy;
    }

    public List<VacancySkill> getSkillList() {
        return skillList;
    }

    @Override
    @JsonIgnore
    public boolean isNew() {
        return isNew;
    }

    public void markNew() {
        this.isNew = true;
    }

    @PostLoad
    @PostPersist
    void markNotNew() {
        this.isNew = false;
    }

    // для сортировки: нижняя граница, а если ее нет - верхняя
    public Integer salaryForSort() {
        if (salaryFrom != null) {
            return salaryFrom;
        }
        return salaryTo;
    }
}
