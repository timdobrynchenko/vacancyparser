package ru.netology.vacancyparser.bench;

import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.Warmup;
import ru.netology.vacancyparser.client.HhPageParser;
import ru.netology.vacancyparser.client.TextMatch;
import ru.netology.vacancyparser.model.Vacancy;

import java.util.List;
import java.util.concurrent.TimeUnit;

// Время и память до и после правок: разбор страницы и поиск по 5000 вакансиям
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@State(Scope.Benchmark)
@Fork(value = 1, jvmArgs = {"-Xms1g", "-Xmx1g"})
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
public class AllocationBenchmark {

    private LegacyHhPageParser legacyParser;
    private HhPageParser parser;
    private BenchData.Page page;
    private List<Vacancy> vacancies;
    private String query;

    @Setup
    public void setUp() throws Exception {
        legacyParser = new LegacyHhPageParser(BenchData.JSON);
        parser = new HhPageParser(BenchData.JSON);
        page = BenchData.pages(1).get(0);
        vacancies = BenchData.vacancies(5000);
        query = "java";
    }

    @Benchmark
    public Vacancy parsePageBefore() {
        return legacyParser.parseVacancy(page.id(), page.html());
    }

    @Benchmark
    public Vacancy parsePageAfter() {
        return parser.parseVacancy(page.id(), page.html());
    }

    // как было раньше
    @Benchmark
    public int searchToLowerCase() {
        int found = 0;
        String part = query.toLowerCase();
        for (Vacancy vacancy : vacancies) {
            String haystack = (vacancy.getTitle() + " " + vacancy.getSkills()).toLowerCase();
            if (haystack.contains(part)) {
                found++;
            }
        }
        return found;
    }

    @Benchmark
    public int searchRegionMatches() {
        int found = 0;
        for (Vacancy vacancy : vacancies) {
            if (TextMatch.containsIgnoreCase(vacancy.getTitle(), query)
                    || TextMatch.containsIgnoreCase(vacancy.getSkills(), query)) {
                found++;
            }
        }
        return found;
    }
}
