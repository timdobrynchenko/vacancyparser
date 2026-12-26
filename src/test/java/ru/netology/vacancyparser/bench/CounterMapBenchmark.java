package ru.netology.vacancyparser.bench;

import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.Threads;
import org.openjdk.jmh.annotations.Warmup;
import org.openjdk.jmh.infra.ThreadParams;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

// 6 потоков одновременно пишут в одну Map
@BenchmarkMode(Mode.Throughput)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Fork(1)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
@Threads(6)
public class CounterMapBenchmark {

    @State(Scope.Benchmark)
    public static class Maps {
        final Map<String, Integer> synchronizedMap = Collections.synchronizedMap(new HashMap<>());
        final Map<String, Integer> concurrentMap = new ConcurrentHashMap<>();
    }

    @State(Scope.Thread)
    public static class Worker {
        String name;

        @org.openjdk.jmh.annotations.Setup
        public void setUp(ThreadParams params) {
            name = "vacancy-worker-" + (params.getThreadIndex() + 1);
        }
    }

    @Benchmark
    public Integer synchronizedMap(Maps maps, Worker worker) {
        return maps.synchronizedMap.merge(worker.name, 1, Integer::sum);
    }

    @Benchmark
    public Integer concurrentHashMap(Maps maps, Worker worker) {
        return maps.concurrentMap.merge(worker.name, 1, Integer::sum);
    }
}
