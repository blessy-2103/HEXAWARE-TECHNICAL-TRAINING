package com.hexaware.day17.set2;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

public class RaceConditionDemo {

    private static class UnsafeBalance {
        long balance;

        UnsafeBalance(long initial) {
            this.balance = initial;
        }

        void deposit(long amount) {
            balance += amount;
        }
    }

    private static class SynchronizedBalance {
        private long balance;

        SynchronizedBalance(long initial) {
            this.balance = initial;
        }

        synchronized void deposit(long amount) {
            balance += amount;
        }

        synchronized long get() {
            return balance;
        }
    }

    public static void runAll() throws InterruptedException {
        int threads = 20;
        int incrementsPerThread = 50_000;
        long initial = 10_000L;
        long expected = initial + (long) threads * incrementsPerThread;

        UnsafeBalance unsafe = new UnsafeBalance(initial);
        runTasks(threads, () -> {
            for (int i = 0; i < incrementsPerThread; i++) {
                unsafe.deposit(1);
            }
        });
        System.out.println("Unsafe balance -> actual=" + unsafe.balance + ", expected=" + expected);

        SynchronizedBalance syncBal = new SynchronizedBalance(initial);
        runTasks(threads, () -> {
            for (int i = 0; i < incrementsPerThread; i++) {
                syncBal.deposit(1);
            }
        });
        System.out.println("Synchronized balance -> actual=" + syncBal.get() + ", expected=" + expected);

        AtomicLong atomicBal = new AtomicLong(initial);
        runTasks(threads, () -> {
            for (int i = 0; i < incrementsPerThread; i++) {
                atomicBal.addAndGet(1);
            }
        });
        System.out.println("AtomicLong balance -> actual=" + atomicBal.get() + ", expected=" + expected);
    }

    private static void runTasks(int poolSize, Runnable task) throws InterruptedException {
        try (ExecutorService pool = Executors.newFixedThreadPool(poolSize)) {
            for (int i = 0; i < poolSize; i++) {
                pool.submit(task);
            }
            pool.shutdown();
            pool.awaitTermination(30, TimeUnit.SECONDS);
        }
    }
}
