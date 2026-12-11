package ru.local.parser;

import org.openjdk.jmh.annotations.*;
import org.openjdk.jmh.runner.Runner;
import org.openjdk.jmh.runner.RunnerException;
import org.openjdk.jmh.runner.options.Options;
import org.openjdk.jmh.runner.options.OptionsBuilder;
import ru.local.parser.entity.Product;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@State(Scope.Thread)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MILLISECONDS)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
@Fork(1)
public class StreamBenchmark {

    private List<Product> products;

    @Setup
    public void setup() {
        products = new ArrayList<>();
        for (int i = 0; i < 100_000; i++) {
            products.add(Product.builder().price((long) i).build());
        }
    }

    @Benchmark
    public List<Product> testForLoop() {
        List<Product> filtered = new ArrayList<>();
        for (Product p : products) {
            if (p.getPrice() > 50000) filtered.add(p);
        }
        return filtered;
    }

    @Benchmark
    public List<Product> testSequentialStream() {
        return products.stream()
                .filter(p -> p.getPrice() > 50000)
                .collect(Collectors.toList());
    }

    @Benchmark
    public List<Product> testParallelStream() {
        return products.parallelStream()
                .filter(p -> p.getPrice() > 50000)
                .collect(Collectors.toList());
    }

    public static void main(String[] args) throws RunnerException {
        Options opt = new OptionsBuilder()
                .include(StreamBenchmark.class.getSimpleName())
                .build();
        new Runner(opt).run();
    }
}