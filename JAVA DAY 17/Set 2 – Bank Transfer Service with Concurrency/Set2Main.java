package com.hexaware.day17.set2;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;

public class Set2Main {

    private static final String URL =
            "jdbc:mysql://localhost:3306/day17_bank_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Kolkata";
    private static final String USER = "root";
    private static final String PASSWORD = "your_password_here";

    private static Connection openConn() throws java.sql.SQLException {
        return DriverManager.getConnection(URL, USER, PASSWORD);
    }

    public static void main(String[] args) throws Exception {
        System.out.println("=== 1. Race Condition vs synchronized vs AtomicLong ===");
        RaceConditionDemo.runAll();

        System.out.println("\n=== 2. Platform vs Virtual Threads (10,000 Simulated I/O Tasks) ===");
        ThreadComparisonBenchmark.compareTenThousandIoTasks();

        System.out.println("\n=== 3 & 4. JDBC Transactions, Rollback & CallableStatement Business Exception ===");
        TransferService service = new TransferService(Set2Main::openConn);

        System.out.println("Cached account 1003 before rollback: " + service.getAccountCached(1003).orElse(null));
        try {
            service.transferTransactional(1003L, 1001L, new BigDecimal("9999.00"));
        } catch (InsufficientFundsException ex) {
            System.out.println("Caught business exception (transactional): " + ex.getMessage());
        }

        try {
            service.transferViaProcedure(1003L, 1002L, new BigDecimal("5000.00"));
        } catch (InsufficientFundsException ex) {
            System.out.println("Caught business exception (procedure): " + ex.getMessage());
        }

        System.out.println("Valid transfer 1001 -> 1002 for ₹1,500.00:");
        service.transferTransactional(1001L, 1002L, new BigDecimal("1500.00"));
        System.out.println("Updated account 1001: " + service.getAccountCached(1001).orElse(null));
        System.out.println("Updated account 1002: " + service.getAccountCached(1002).orElse(null));
    }
}
