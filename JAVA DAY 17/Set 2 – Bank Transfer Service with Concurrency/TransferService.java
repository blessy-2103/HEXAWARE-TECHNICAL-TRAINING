package com.hexaware.day17.set2;

import java.math.BigDecimal;
import java.sql.*;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public class TransferService {

    @FunctionalInterface
    public interface ConnectionSupplier {
        Connection get() throws SQLException;
    }

    private final ConnectionSupplier connectionSupplier;
    private final ConcurrentHashMap<Long, Account> accountCache = new ConcurrentHashMap<>();

    public TransferService(ConnectionSupplier connectionSupplier) {
        this.connectionSupplier = connectionSupplier;
    }

    public Optional<Account> getAccountCached(long accountId) {
        Account cached = accountCache.get(accountId);
        if (cached != null) {
            return Optional.of(cached);
        }

        String sql = "SELECT account_id, holder_name, balance FROM accounts WHERE account_id = ?";
        try (Connection conn = connectionSupplier.get();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, accountId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                Account fresh = new Account(
                        rs.getLong("account_id"),
                        rs.getString("holder_name"),
                        rs.getBigDecimal("balance")
                );
                accountCache.put(accountId, fresh);
                return Optional.of(fresh);
            }
        } catch (SQLException e) {
            throw new TransferFailedException("Failed to load account " + accountId, e);
        }
    }

    public void transferTransactional(long fromId, long toId, BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Transfer amount must be positive.");
        }
        if (fromId == toId) {
            throw new IllegalArgumentException("Source and destination accounts must differ.");
        }

        String debitSql = "UPDATE accounts SET balance = balance - ? WHERE account_id = ? AND balance >= ?";
        String creditSql = "UPDATE accounts SET balance = balance + ? WHERE account_id = ?";

        try (Connection conn = connectionSupplier.get()) {
            boolean previousAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement debitPs = conn.prepareStatement(debitSql)) {
                    debitPs.setBigDecimal(1, amount);
                    debitPs.setLong(2, fromId);
                    debitPs.setBigDecimal(3, amount);
                    int debited = debitPs.executeUpdate();
                    if (debited == 0) {
                        throw new InsufficientFundsException("Insufficient funds or missing source account " + fromId);
                    }
                }

                try (PreparedStatement creditPs = conn.prepareStatement(creditSql)) {
                    creditPs.setBigDecimal(1, amount);
                    creditPs.setLong(2, toId);
                    int credited = creditPs.executeUpdate();
                    if (credited == 0) {
                        throw new TransferFailedException("Destination account not found: " + toId, null);
                    }
                }

                conn.commit();
                accountCache.remove(fromId);
                accountCache.remove(toId);
            } catch (Exception ex) {
                try {
                    conn.rollback();
                    System.out.println("[ROLLBACK] Transaction rolled back due to: " + ex.getMessage());
                } catch (SQLException rbEx) {
                    ex.addSuppressed(rbEx);
                }
                if (ex instanceof RuntimeException re) {
                    throw re;
                }
                throw new TransferFailedException("Transfer failed and rolled back.", ex);
            } finally {
                try {
                    conn.setAutoCommit(previousAutoCommit);
                } catch (SQLException ignored) {
                }
            }
        } catch (SQLException e) {
            throw new TransferFailedException("Database connection error during transfer.", e);
        }
    }

    public void transferViaProcedure(long fromId, long toId, BigDecimal amount) {
        String callSql = "{CALL sp_transfer_funds(?, ?, ?)}";
        try (Connection conn = connectionSupplier.get();
             CallableStatement cs = conn.prepareCall(callSql)) {

            cs.setLong(1, fromId);
            cs.setLong(2, toId);
            cs.setBigDecimal(3, amount);
            cs.execute();

            accountCache.remove(fromId);
            accountCache.remove(toId);
        } catch (SQLException e) {
            String msg = e.getMessage() != null ? e.getMessage() : "";
            if ("45000".equals(e.getSQLState()) && msg.contains("INSUFFICIENT_FUNDS")) {
                throw new InsufficientFundsException("Stored procedure rejected transfer: insufficient funds.");
            }
            throw new TransferFailedException("Stored procedure transfer error (SQLState=" + e.getSQLState() + ")", e);
        }
    }
}
