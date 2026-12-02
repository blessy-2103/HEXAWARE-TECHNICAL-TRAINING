package com.hexaware.day17.set2;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

public class ThreadComparisonBenchmark {

    public record BenchmarkResult(String mode, long elapsedMs, long usedHeapMbBefore, long usedHeapMbAfter) {}

    public static void compareTenThousandIoTasks() throws Exception {
        int taskCount = 10_000;
        Duration ioDelay = Duration.ofMillis(10);

        BenchmarkResult platformResult;
        try (ExecutorService platformPool = Executors.newFixedThreadPool(200)) {
            platformResult = executeBenchmark("Platform Pool (200)", platformPool, taskCount, ioDelay);
        }

        BenchmarkResult virtualResult;
        try (ExecutorService virtualPool = Executors.newVirtualThreadPerTaskExecutor()) {
            virtualResult = executeBenchmark("Virtual Thread Per Task", virtualPool, taskCount, ioDelay);
        }

        System.out.printf("%-26s | %10s | %14s | %14s%n", "Executor", "Time (ms)", "Heap Before", "Heap After");
        System.out.println("-".repeat(74));
        printRow(platformResult);
        printRow(virtualResult);
    }

    private static BenchmarkResult executeBenchmark(
            String label, ExecutorService executor, int count, Duration sleepDuration) throws Exception {
        Runtime rt = Runtime.getRuntime();
        rt.gc();
        long beforeMb = (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024);

        List<Callable<Integer>> tasks = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            tasks.add(() -> {
                Thread.sleep(sleepDuration);
                return 1;
            });
        }

        long startNs = System.nanoTime();
        List<Future<Integer>> futures = executor.invokeAll(tasks);
        for (Future<Integer> f : futures) {
            f.get();
        }
        long elapsedMs = (System.nanoTime() - startNs) / 1_000_000;
        long afterMb = (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024);

        return new BenchmarkResult(label, elapsedMs, beforeMb, afterMb);
    }

    private static void printRow(BenchmarkResult r) {
        System.out.printf("%-26s | %10d | %11d MB | %11d MB%n",
                r.mode(), r.elapsedMs(), r.usedHeapMbBefore(), r.usedHeapMbAfter());
    }
}
