package ru.netology.vacancyparser.model;

import java.util.List;

// Ответ /api/stats/skills
public record SkillStats(String city, long vacanciesScanned, String mode, List<SkillCount> top) {
}
