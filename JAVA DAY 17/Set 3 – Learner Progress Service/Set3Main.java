package com.hexaware.day17.set3;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

public class Set3Main {

    private static final String JDBC_URL =
            "jdbc:mysql://localhost:3306/day17_learner_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Kolkata&connectTimeout=3000&socketTimeout=5000";
    private static final String DB_USER = "root";
    private static final String DB_PASSWORD = "your_password_here";

    public static void main(String[] args) throws Exception {
        ConnectionFactory factory = ConnectionFactory.driverManager(JDBC_URL, DB_USER, DB_PASSWORD);
        LearnerDao dao = new LearnerDao(factory);

        System.out.println("=== 1. CRUD via PreparedStatement & ConnectionFactory ===");
        long newId = dao.create(new Learner(null, "Nandini Rao", "JAVA-FS-2026", 45, null));
        System.out.println("Created learner ID: " + newId);
        dao.findById(newId).ifPresent(l -> System.out.println("Fetched: " + l));
        System.out.println("Updated progress to 80%: " + dao.updateProgress(newId, 80));
        System.out.println("Deleted test learner: " + dao.delete(newId));

        System.out.println("\n=== 2. Read View & Batch Update 500 Rows ===");
        dao.getProgressFromView(1L).ifPresent(p -> System.out.println("View sample (ID 1): " + p));

        List<ProgressUpdateItem> updates = new ArrayList<>(500);
        for (long id = 1; id <= 500; id++) {
            updates.add(new ProgressUpdateItem(id, (int) ((id * 11) % 101)));
        }

        long t0 = System.nanoTime();
        int[] batchRes = dao.batchUpdateProgress(updates, 100);
        long batchMs = (System.nanoTime() - t0) / 1_000_000;

        long t1 = System.nanoTime();
        int[] singleRes = dao.sequentialIndividualUpdates(updates);
        long singleMs = (System.nanoTime() - t1) / 1_000_000;

        System.out.println("Batch updated rows: " + batchRes.length + " in " + batchMs + " ms");
        System.out.println("Individual updates rows: " + singleRes.length + " in " + singleMs + " ms");

        System.out.println("\n=== 3. Load 50 Learners Concurrently with Callable & Future ===");
        List<LearnerProgress> loaded = loadFiftyLearnersConcurrently(dao, 50);
        System.out.println("Successfully loaded " + loaded.size() + " learner progress records.");
        loaded.stream().limit(5).forEach(System.out::println);
    }

    private static List<LearnerProgress> loadFiftyLearnersConcurrently(LearnerDao dao, int count)
            throws InterruptedException {
        List<Callable<LearnerProgress>> callables = new ArrayList<>(count);
        for (long id = 1; id <= count; id++) {
            final long learnerId = id;
            callables.add(() -> dao.getProgressFromView(learnerId)
                    .orElseThrow(() -> new IllegalStateException("Learner not found: " + learnerId)));
        }

        List<LearnerProgress> results = new ArrayList<>(count);
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<LearnerProgress>> futures = executor.invokeAll(callables);
            for (Future<LearnerProgress> future : futures) {
                try {
                    results.add(future.get());
                } catch (ExecutionException e) {
                    System.err.println("Failed loading learner: " + e.getCause().getMessage());
                }
            }
        }
        return results;
    }
}
