package ru.netology.vacancyparser.client;

import org.junit.jupiter.api.Test;
import ru.netology.vacancyparser.bench.LegacyHhPageParserAccess;
import ru.netology.vacancyparser.model.Vacancy;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

// Парсер достает из страницы-примера те же данные, что в самом примере
class SamplePagesParseTest {

    private final JsonMapper json = JsonMapper.builder().build();

    @Test
    void parsedPageEqualsSample() throws Exception {
        SampleVacancies samples = new SampleVacancies(json);
        SamplePages pages = new SamplePages(json);
        HhPageParser parser = new HhPageParser(json);
        List<String> ids = samples.searchIds("", Integer.MAX_VALUE);
        assertEquals(12, ids.size());
        for (String id : ids) {
            Vacancy sample = samples.findById(id).orElseThrow();
            String html = pages.render(sample);
            assertTrue(html.length() > 30_000, "страница похожа по размеру на настоящую");
            Vacancy parsed = parser.parseVacancy(id, html);
            assertEquals(sample.getTitle(), parsed.getTitle(), id);
            assertEquals(sample.getCompany(), parsed.getCompany(), id);
            assertEquals(sample.getCity(), parsed.getCity(), id);
            assertEquals(sample.getSalaryFrom(), parsed.getSalaryFrom(), id);
            assertEquals(sample.getSalaryTo(), parsed.getSalaryTo(), id);
            assertEquals(sample.getCurrency(), parsed.getCurrency(), id);
            assertEquals(sample.getSkills(), parsed.getSkills(), id);
            assertEquals(sample.getRequirements(), parsed.getRequirements(), id);
            assertEquals(sample.getPublishedAt(), parsed.getPublishedAt(), id);
            assertEquals(sample.getSalaryText(), parsed.getSalaryText(), id);

            Vacancy legacy = LegacyHhPageParserAccess.parse(json, id, html);
            assertEquals(legacy.getTitle(), parsed.getTitle());
            assertEquals(legacy.getSalaryText(), parsed.getSalaryText());
            assertEquals(legacy.getRequirements(), parsed.getRequirements());
            assertEquals(legacy.getSkills(), parsed.getSkills());
        }
    }

    @Test
    void normalizeSpaces() {
        assertEquals("от 150 000 ₽", HhPageParser.normalizeSpaces(" от 150 000 ₽ "));
        String plain = "Java-разработчик";
        assertEquals(plain, HhPageParser.normalizeSpaces(plain));
    }

    @Test
    void textMatch() {
        assertTrue(TextMatch.containsIgnoreCase("Senior JAVA Developer", "java"));
        assertTrue(TextMatch.containsIgnoreCase("Разработчик", "РАЗРАБ"));
        assertTrue(TextMatch.containsIgnoreCase("Java", ""));
        assertFalse(TextMatch.containsIgnoreCase("Python", "java"));
        assertFalse(TextMatch.containsIgnoreCase(null, "java"));
        assertFalse(TextMatch.containsIgnoreCase("Ja", "java"));
    }
}
