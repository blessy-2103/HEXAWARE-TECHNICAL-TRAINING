package com.hexaware.day17.set1;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

public class Set1Main {

    public static void main(String[] args) throws Exception {
        OrderDao dao = new OrderDao();

        System.out.println("=== 1. CRUD with PreparedStatement ===");
        long createdId = dao.create(new Order(null, "Karthik Subramanian", 1L, 2, "CREATED", null));
        System.out.println("Created order ID: " + createdId);
        dao.findById(createdId).ifPresent(o -> System.out.println("Found: " + o));
        System.out.println("Updated status: " + dao.updateStatus(createdId, "PACKED"));
        System.out.println("Deleted order: " + dao.delete(createdId));
        System.out.println("Total orders after CRUD test: " + dao.list().size());

        System.out.println("\n=== 2. Stored Procedure & Insufficient Stock Rollback ===");
        PlaceOrderResult insufficientResult = dao.placeOrderViaProcedure("Meera Krishnan", 2L, 999);
        System.out.println("Rollback test result -> orderId=" + insufficientResult.orderId()
                + ", status=" + insufficientResult.statusMessage());

        PlaceOrderResult validResult = dao.placeOrderViaProcedure("Meera Krishnan", 2L, 1);
        System.out.println("Valid order result -> orderId=" + validResult.orderId()
                + ", status=" + validResult.statusMessage());

        System.out.println("\n=== 3. SQL Injection Demo vs PreparedStatement Fix ===");
        String payload = "' OR '1'='1";
        List<Order> leakedRows = dao.findByCustomerNameVulnerable(payload);
        System.out.println("Vulnerable Statement with payload [" + payload + "] returned " + leakedRows.size() + " rows:");
        leakedRows.forEach(r -> System.out.println("  " + r));

        List<Order> safeRows = dao.findByCustomerNameSafe(payload);
        System.out.println("PreparedStatement with payload [" + payload + "] returned " + safeRows.size() + " rows.");

        System.out.println("\n=== 4. View vw_order_summary Mapped to Records ===");
        dao.getOrderSummaries().forEach(System.out::println);

        System.out.println("\n=== 5. 20 Concurrent Orders via Virtual Thread Executor ===");
        runConcurrentOrders(dao, 20);
    }

    private static void runConcurrentOrders(OrderDao dao, int count) throws InterruptedException {
        List<Callable<String>> tasks = new ArrayList<>(count);
        for (int i = 1; i <= count; i++) {
            final int idx = i;
            tasks.add(() -> {
                try {
                    // Each call opens its own Connection inside OrderDao (never share one Connection across threads)
                    PlaceOrderResult res = dao.placeOrderViaProcedure("Buyer-" + idx, 1L, 1);
                    return "Task-" + idx + " [" + Thread.currentThread() + "] -> " + res;
                } catch (SQLException e) {
                    return "Task-" + idx + " failed: " + e.getMessage();
                }
            });
        }

        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<String>> futures = executor.invokeAll(tasks);
            for (Future<String> f : futures) {
                try {
                    System.out.println(f.get());
                } catch (ExecutionException e) {
                    System.out.println("Execution error: " + e.getCause().getMessage());
                }
            }
        }
    }
}
