package com.hexaware.day17.set3;

import java.sql.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class LearnerDao {

    private static final int QUERY_TIMEOUT_SECONDS = 5;
    private static final int MAX_RETRIES = 2;

    private final ConnectionFactory connectionFactory;

    public LearnerDao(ConnectionFactory connectionFactory) {
        this.connectionFactory = connectionFactory;
    }

    public long create(Learner learner) {
        String sql = "INSERT INTO learners (full_name, course_code, completion_pct) VALUES (?, ?, ?)";
        return executeWithRetry("createLearner", () -> {
            try (Connection conn = connectionFactory.openConnection();
                 PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setQueryTimeout(QUERY_TIMEOUT_SECONDS);
                ps.setString(1, learner.fullName());
                ps.setString(2, learner.courseCode());
                ps.setInt(3, learner.completionPct());

                int rows = ps.executeUpdate();
                if (rows == 0) {
                    throw new SQLException("Insert affected 0 rows");
                }
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        return keys.getLong(1);
                    }
                    throw new SQLException("No generated key returned");
                }
            }
        });
    }

    public Optional<Learner> findById(long learnerId) {
        String sql = "SELECT learner_id, full_name, course_code, completion_pct, updated_at FROM learners WHERE learner_id = ?";
        return executeWithRetry("findLearnerById", () -> {
            try (Connection conn = connectionFactory.openConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setQueryTimeout(QUERY_TIMEOUT_SECONDS);
                ps.setLong(1, learnerId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        return Optional.empty();
                    }
                    return Optional.of(mapToLearner(rs));
                }
            }
        });
    }

    public boolean updateProgress(long learnerId, int completionPct) {
        String sql = "UPDATE learners SET completion_pct = ? WHERE learner_id = ?";
        return executeWithRetry("updateProgress", () -> {
            try (Connection conn = connectionFactory.openConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setQueryTimeout(QUERY_TIMEOUT_SECONDS);
                ps.setInt(1, completionPct);
                ps.setLong(2, learnerId);
                return ps.executeUpdate() > 0;
            }
        });
    }

    public boolean delete(long learnerId) {
        String sql = "DELETE FROM learners WHERE learner_id = ?";
        return executeWithRetry("deleteLearner", () -> {
            try (Connection conn = connectionFactory.openConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setQueryTimeout(QUERY_TIMEOUT_SECONDS);
                ps.setLong(1, learnerId);
                return ps.executeUpdate() > 0;
            }
        });
    }

    public List<Learner> listAll() {
        String sql = "SELECT learner_id, full_name, course_code, completion_pct, updated_at FROM learners ORDER BY learner_id";
        return executeWithRetry("listLearners", () -> {
            List<Learner> list = new ArrayList<>();
            try (Connection conn = connectionFactory.openConnection();
                 PreparedStatement ps = conn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                ps.setQueryTimeout(QUERY_TIMEOUT_SECONDS);
                while (rs.next()) {
                    list.add(mapToLearner(rs));
                }
            }
            return list;
        });
    }

    public Optional<LearnerProgress> getProgressFromView(long learnerId) {
        String sql = "SELECT learner_id, full_name, course_code, completion_pct, updated_at " +
                     "FROM vw_learner_progress WHERE learner_id = ?";
        return executeWithRetry("getProgressFromView", () -> {
            try (Connection conn = connectionFactory.openConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setQueryTimeout(QUERY_TIMEOUT_SECONDS);
                ps.setLong(1, learnerId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        return Optional.empty();
                    }
                    Timestamp ts = rs.getTimestamp("updated_at");
                    return Optional.of(new LearnerProgress(
                            rs.getLong("learner_id"),
                            rs.getString("full_name"),
                            rs.getString("course_code"),
                            rs.getInt("completion_pct"),
                            ts != null ? ts.toInstant() : null
                    ));
                }
            }
        });
    }

    public int[] batchUpdateProgress(List<ProgressUpdateItem> updates, int chunkSize) {
        String sql = "UPDATE learners SET completion_pct = ? WHERE learner_id = ?";
        return executeWithRetry("batchUpdateProgress", () -> {
            try (Connection conn = connectionFactory.openConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setQueryTimeout(QUERY_TIMEOUT_SECONDS);
                boolean prevAutoCommit = conn.getAutoCommit();
                conn.setAutoCommit(false);
                try {
                    int count = 0;
                    List<Integer> allCounts = new ArrayList<>(updates.size());
                    for (ProgressUpdateItem item : updates) {
                        ps.setInt(1, item.newCompletionPct());
                        ps.setLong(2, item.learnerId());
                        ps.addBatch();
                        count++;
                        if (count % chunkSize == 0) {
                            for (int r : ps.executeBatch()) {
                                allCounts.add(r);
                            }
                            ps.clearBatch();
                        }
                    }
                    if (count % chunkSize != 0) {
                        for (int r : ps.executeBatch()) {
                            allCounts.add(r);
                        }
                        ps.clearBatch();
                    }
                    conn.commit();
                    return allCounts.stream().mapToInt(Integer::intValue).toArray();
                } catch (Exception ex) {
                    try {
                        conn.rollback();
                    } catch (SQLException rbEx) {
                        ex.addSuppressed(rbEx);
                    }
                    if (ex instanceof SQLException sqlEx) {
                        throw sqlEx;
                    }
                    throw new SQLException("Batch update failed", ex);
                } finally {
                    try {
                        conn.setAutoCommit(prevAutoCommit);
                    } catch (SQLException ignored) {
                    }
                }
            }
        });
    }

    public int[] sequentialIndividualUpdates(List<ProgressUpdateItem> updates) {
        String sql = "UPDATE learners SET completion_pct = ? WHERE learner_id = ?";
        return executeWithRetry("sequentialIndividualUpdates", () -> {
            int[] counts = new int[updates.size()];
            try (Connection conn = connectionFactory.openConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setQueryTimeout(QUERY_TIMEOUT_SECONDS);
                for (int i = 0; i < updates.size(); i++) {
                    ProgressUpdateItem item = updates.get(i);
                    ps.setInt(1, item.newCompletionPct());
                    ps.setLong(2, item.learnerId());
                    counts[i] = ps.executeUpdate();
                }
            }
            return counts;
        });
    }

    private Learner mapToLearner(ResultSet rs) throws SQLException {
        Timestamp ts = rs.getTimestamp("updated_at");
        Instant updated = ts != null ? ts.toInstant() : null;
        return new Learner(
                rs.getLong("learner_id"),
                rs.getString("full_name"),
                rs.getString("course_code"),
                rs.getInt("completion_pct"),
                updated
        );
    }

    @FunctionalInterface
    private interface SqlOperation<T> {
        T execute() throws SQLException;
    }

    private <T> T executeWithRetry(String operationName, SqlOperation<T> op) {
        int attempt = 0;
        while (true) {
            try {
                return op.execute();
            } catch (SQLException ex) {
                boolean isTransient = isTransientSqlException(ex);
                // Never log DB passwords, usernames, or raw connection strings
                System.err.printf("[DB_WARN] op=%s attempt=%d transient=%s sqlState=%s code=%d msg=%s%n",
                        operationName, attempt + 1, isTransient, ex.getSQLState(), ex.getErrorCode(), sanitizeMessage(ex.getMessage()));
                if (!isTransient || attempt >= MAX_RETRIES) {
                    throw new LearnerDataAccessException(
                            "Operation '" + operationName + "' failed (" + sanitizeMessage(ex.getMessage()) + ")",
                            isTransient,
                            ex
                    );
                }
                attempt++;
                try {
                    Thread.sleep(50L * attempt);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw new LearnerDataAccessException("Interrupted during retry for " + operationName, false, ie);
                }
            }
        }
    }

    private boolean isTransientSqlException(SQLException ex) {
        if (ex instanceof SQLTransientException || ex instanceof SQLTimeoutException) {
            return true;
        }
        String state = ex.getSQLState();
        // MySQL deadlock (40001) or transient connection/lock error codes
        return "40001".equals(state) || ex.getErrorCode() == 1213 || ex.getErrorCode() == 1205;
    }

    private String sanitizeMessage(String raw) {
        if (raw == null) {
            return "unknown error";
        }
        return raw.replaceAll("(?i)(password|pwd|user)=[^&;\\s]+", "$1=***");
    }
}
