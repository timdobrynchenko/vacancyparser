package ru.netology.vacancyparser.bench;

import ru.netology.vacancyparser.model.Vacancy;
import tools.jackson.databind.json.JsonMapper;

// Чтобы вызвать старый парсер из теста в другом пакете
public final class LegacyHhPageParserAccess {

    private LegacyHhPageParserAccess() {
    }

    public static Vacancy parse(JsonMapper json, String id, String html) {
        return new LegacyHhPageParser(json).parseVacancy(id, html);
    }
}
