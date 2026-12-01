package com.hexaware.day17.set1;

import java.sql.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class OrderDao {

    public long create(Order order) throws SQLException {
        String sql = "INSERT INTO orders (customer_name, product_id, quantity, status) VALUES (?, ?, ?, ?)";
        try (Connection conn = DbConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            ps.setString(1, order.customerName());
            ps.setLong(2, order.productId());
            ps.setInt(3, order.quantity());
            ps.setString(4, order.status() != null ? order.status() : "CREATED");

            int affected = ps.executeUpdate();
            if (affected == 0) {
                throw new SQLException("Creating order failed, no rows affected.");
            }

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getLong(1);
                }
                throw new SQLException("Creating order failed, no ID obtained.");
            }
        }
    }

    public Optional<Order> findById(long orderId) throws SQLException {
        String sql = "SELECT order_id, customer_name, product_id, quantity, status, created_at FROM orders WHERE order_id = ?";
        try (Connection conn = DbConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, orderId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                return Optional.of(mapRowToOrder(rs));
            }
        }
    }

    public boolean updateStatus(long orderId, String newStatus) throws SQLException {
        String sql = "UPDATE orders SET status = ? WHERE order_id = ?";
        try (Connection conn = DbConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, newStatus);
            ps.setLong(2, orderId);
            return ps.executeUpdate() > 0;
        }
    }

    public boolean delete(long orderId) throws SQLException {
        String sql = "DELETE FROM orders WHERE order_id = ?";
        try (Connection conn = DbConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, orderId);
            return ps.executeUpdate() > 0;
        }
    }

    public List<Order> list() throws SQLException {
        String sql = "SELECT order_id, customer_name, product_id, quantity, status, created_at FROM orders ORDER BY order_id";
        List<Order> results = new ArrayList<>();
        try (Connection conn = DbConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                results.add(mapRowToOrder(rs));
            }
        }
        return results;
    }

    public PlaceOrderResult placeOrderViaProcedure(String customerName, long productId, int quantity) throws SQLException {
        String callSql = "{CALL sp_place_order(?, ?, ?, ?, ?)}";
        try (Connection conn = DbConfig.getConnection();
             CallableStatement cs = conn.prepareCall(callSql)) {

            cs.setString(1, customerName);
            cs.setLong(2, productId);
            cs.setInt(3, quantity);
            cs.registerOutParameter(4, Types.BIGINT);
            cs.registerOutParameter(5, Types.VARCHAR);

            cs.execute();

            long rawId = cs.getLong(4);
            Long orderId = cs.wasNull() ? null : rawId;
            String statusMsg = cs.getString(5);

            return new PlaceOrderResult(orderId, statusMsg);
        }
    }

    public List<Order> findByCustomerNameVulnerable(String customerNameInput) throws SQLException {
        // Deliberately vulnerable string concatenation for demonstration
        String sql = "SELECT order_id, customer_name, product_id, quantity, status, created_at " +
                     "FROM orders WHERE customer_name = '" + customerNameInput + "'";
        List<Order> results = new ArrayList<>();
        try (Connection conn = DbConfig.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            while (rs.next()) {
                results.add(mapRowToOrder(rs));
            }
        }
        return results;
    }

    public List<Order> findByCustomerNameSafe(String customerNameInput) throws SQLException {
        String sql = "SELECT order_id, customer_name, product_id, quantity, status, created_at " +
                     "FROM orders WHERE customer_name = ?";
        List<Order> results = new ArrayList<>();
        try (Connection conn = DbConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, customerNameInput);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    results.add(mapRowToOrder(rs));
                }
            }
        }
        return results;
    }

    public List<OrderSummary> getOrderSummaries() throws SQLException {
        String sql = "SELECT order_id, customer_name, product_name, quantity, price, total_amount, status " +
                     "FROM vw_order_summary ORDER BY order_id";
        List<OrderSummary> summaries = new ArrayList<>();
        try (Connection conn = DbConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                summaries.add(new OrderSummary(
                        rs.getLong("order_id"),
                        rs.getString("customer_name"),
                        rs.getString("product_name"),
                        rs.getInt("quantity"),
                        rs.getBigDecimal("price"),
                        rs.getBigDecimal("total_amount"),
                        rs.getString("status")
                ));
            }
        }
        return summaries;
    }

    private Order mapRowToOrder(ResultSet rs) throws SQLException {
        Timestamp ts = rs.getTimestamp("created_at");
        Instant created = ts != null ? ts.toInstant() : null;
        return new Order(
                rs.getLong("order_id"),
                rs.getString("customer_name"),
                rs.getLong("product_id"),
                rs.getInt("quantity"),
                rs.getString("status"),
                created
        );
    }
}
