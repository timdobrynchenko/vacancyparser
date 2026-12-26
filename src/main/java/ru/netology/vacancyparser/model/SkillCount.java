package ru.netology.vacancyparser.model;

// Навык и в скольких вакансиях он встречается
public record SkillCount(String skill, long vacancies) {
}
