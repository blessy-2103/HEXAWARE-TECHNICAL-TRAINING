package com.hexaware.day17.set3;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

@FunctionalInterface
public interface ConnectionFactory {
    Connection openConnection() throws SQLException;

    static ConnectionFactory driverManager(String jdbcUrl, String username, String password) {
        return () -> DriverManager.getConnection(jdbcUrl, username, password);
    }
}
