package ru.netology.vacancyparser.bench;

import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Param;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.TearDown;
import org.openjdk.jmh.annotations.Warmup;
import ru.netology.vacancyparser.client.HhPageParser;
import ru.netology.vacancyparser.model.Vacancy;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

// 120 страниц пятью способами: цикл, Stream, parallelStream, пул из 6 потоков и виртуальные потоки
// latencyMs - пауза перед каждой страницей вместо ожидания сети
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MILLISECONDS)
@State(Scope.Benchmark)
@Fork(value = 1, jvmArgs = {"-Xms1g", "-Xmx1g"})
@Warmup(iterations = 3, time = 2)
@Measurement(iterations = 5, time = 2)
public class ParseStrategiesBenchmark {

    private static final int PAGES = 120;

    @Param({"0", "5"})
    public int latencyMs;

    private HhPageParser parser;
    private List<BenchData.Page> pages;
    private ExecutorService pool;
    private ExecutorService virtualThreads;

    @Setup
    public void setUp() throws Exception {
        parser = new HhPageParser(BenchData.JSON);
        pages = BenchData.pages(PAGES);
        pool = Executors.newFixedThreadPool(6);
        virtualThreads = Executors.newVirtualThreadPerTaskExecutor();
    }

    @TearDown
    public void tearDown() {
        pool.shutdownNow();
        virtualThreads.shutdownNow();
    }

    private Vacancy loadAndParse(BenchData.Page page) {
        if (latencyMs > 0) {
            try {
                Thread.sleep(latencyMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(e);
            }
        }
        return parser.parseVacancy(page.id(), page.html());
    }

    @Benchmark
    public List<Vacancy> forLoop() {
        List<Vacancy> result = new ArrayList<>(PAGES);
        for (BenchData.Page page : pages) {
            result.add(loadAndParse(page));
        }
        return result;
    }

    @Benchmark
    public List<Vacancy> stream() {
        return pages.stream().map(this::loadAndParse).toList();
    }

    @Benchmark
    public List<Vacancy> parallelStream() {
        return pages.parallelStream().map(this::loadAndParse).toList();
    }

    @Benchmark
    public List<Vacancy> fixedPool6() throws Exception {
        return runAll(pool);
    }

    @Benchmark
    public List<Vacancy> virtualThreads() throws Exception {
        return runAll(virtualThreads);
    }

    private List<Vacancy> runAll(ExecutorService executor) throws Exception {
        List<Callable<Vacancy>> tasks = new ArrayList<>(PAGES);
        for (BenchData.Page page : pages) {
            tasks.add(() -> loadAndParse(page));
        }
        List<Vacancy> result = new ArrayList<>(PAGES);
        for (Future<Vacancy> future : executor.invokeAll(tasks)) {
            result.add(future.get());
        }
        return result;
    }
}
