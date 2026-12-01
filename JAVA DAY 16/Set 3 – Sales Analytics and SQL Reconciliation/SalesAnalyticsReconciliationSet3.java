import java.time.LocalDate;
import java.time.Month;
import java.util.*;
import java.util.function.BinaryOperator;
import java.util.stream.Collectors;

public class SalesAnalyticsReconciliationSet3 {

    // Task 3: Custom exception for missing/invalid price data quality issues
    public static class DataQualityException extends RuntimeException {
        private final String orderId;

        public DataQualityException(String orderId, String message) {
            super(message);
            this.orderId = orderId;
        }

        public String getOrderId() {
            return orderId;
        }
    }

    public static final class SaleOrder {
        private final String orderId;
        private final String customerId;
        private final String category;
        private final String region;
        private final String city;
        private final LocalDate orderDate;
        private final int quantity;
        private final Double unitPrice; // nullable to simulate missing price rows

        public SaleOrder(String orderId, String customerId, String category,
                         String region, String city, LocalDate orderDate,
                         int quantity, Double unitPrice) {
            this.orderId = orderId;
            this.customerId = customerId;
            this.category = category;
            this.region = region;
            this.city = city;
            this.orderDate = orderDate;
            this.quantity = quantity;
            this.unitPrice = unitPrice;
        }

        public String getOrderId() { return orderId; }
        public String getCustomerId() { return customerId; }
        public String getCategory() { return category; }
        public String getRegion() { return region; }
        public String getCity() { return city; }
        public LocalDate getOrderDate() { return orderDate; }
        public int getQuantity() { return quantity; }
        public Double getUnitPrice() { return unitPrice; }

        public double getLineTotal() {
            return quantity * unitPrice;
        }
    }

    // Validates and extracts a clean SaleOrder, throwing DataQualityException if unitPrice is missing/invalid
    public static Optional<SaleOrder> sanitizeOrder(SaleOrder raw, List<String> qualityIssues) {
        try {
            if (raw.getUnitPrice() == null || raw.getUnitPrice() <= 0.0 || raw.getQuantity() <= 0) {
                throw new DataQualityException(
                        raw.getOrderId(),
                        "Missing or invalid price/quantity for order " + raw.getOrderId()
                );
            }
            return Optional.of(raw);
        } catch (DataQualityException ex) {
            qualityIssues.add(ex.getOrderId() + ": " + ex.getMessage());
            return Optional.empty();
        }
    }

    // 1a. Revenue per category
    public static Map<String, Double> revenuePerCategory(List<SaleOrder> validOrders) {
        return validOrders.stream()
                .collect(Collectors.groupingBy(
                        SaleOrder::getCategory,
                        TreeMap::new,
                        Collectors.summingDouble(SaleOrder::getLineTotal)
                ));
    }

    // 1b. Top-N customers by total spend
    public static List> topNCustomers(List<SaleOrder> validOrders, int topN) {
        Map<String, Double> spendByCustomer = validOrders.stream()
                .collect(Collectors.groupingBy(
                        SaleOrder::getCustomerId,
                        Collectors.summingDouble(SaleOrder::getLineTotal)
                ));

        return spendByCustomer.entrySet().stream()
                .sorted(Map.Entry.<String, Double>comparingByValue().reversed()
                        .thenComparing(Map.Entry::getKey))
                .limit(topN)
                .collect(Collectors.toList());
    }

    // 1c. Partition of orders into high-value (>= 5000) and low-value (< 5000)
    public static Map<Boolean, List<SaleOrder>> partitionByHighValue(List<SaleOrder> validOrders, double threshold) {
        return validOrders.stream()
                .collect(Collectors.partitioningBy(order -> order.getLineTotal() >= threshold));
    }

    // 1d. Month-wise sales
    public static Map<Month, Double> monthWiseSales(List<SaleOrder> validOrders) {
        return validOrders.stream()
                .collect(Collectors.groupingBy(
                        order -> order.getOrderDate().getMonth(),
                        TreeMap::new,
                        Collectors.summingDouble(SaleOrder::getLineTotal)
                ));
    }

    // 1e. Repeat customers (customers with > 1 order)
    public static Map<String, Long> repeatCustomers(List<SaleOrder> validOrders) {
        return validOrders.stream()
                .collect(Collectors.groupingBy(SaleOrder::getCustomerId, Collectors.counting()))
                .entrySet().stream()
                .filter(entry -> entry.getValue() > 1L)
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed()
                        .thenComparing(Map.Entry::getKey))
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        Map.Entry::getValue,
                        (a, b) -> a,
                        LinkedHashMap::new
                ));
    }

    // 1f. Average basket value (average order total across valid orders)
    public static double averageBasketValue(List<SaleOrder> validOrders) {
        return validOrders.stream()
                .mapToDouble(SaleOrder::getLineTotal)
                .average()
                .orElse(0.0);
    }

    // 2a. Multi-level grouping: region -> city -> order count
    public static Map<String, Map<String, Long>> regionCityOrderCount(List<SaleOrder> validOrders) {
        return validOrders.stream()
                .collect(Collectors.groupingBy(
                        SaleOrder::getRegion,
                        TreeMap::new,
                        Collectors.groupingBy(
                                SaleOrder::getCity,
                                TreeMap::new,
                                Collectors.counting()
                        )
                ));
    }

    // 2b. Collectors.toMap with merge function (highest single-order value per category)
    public static Map<String, Double> highestOrderByCategoryWithMerge(List<SaleOrder> validOrders) {
        BinaryOperator<Double> keepHigherAmount = Double::max;
        return validOrders.stream()
                .collect(Collectors.toMap(
                        SaleOrder::getCategory,
                        SaleOrder::getLineTotal,
                        keepHigherAmount,
                        TreeMap::new
                ));
    }

    public static void main(String[] args) {
        List<SaleOrder> rawOrders = List.of(
                new SaleOrder("O-1", "C-101", "Electronics", "South", "Chennai",   LocalDate.of(2026, 10, 5),  1, 12000.0),
                new SaleOrder("O-2", "C-102", "Apparel",     "South", "Coimbatore",LocalDate.of(2026, 10, 12), 3, 1500.0),
                new SaleOrder("O-3", "C-101", "Accessories", "South", "Chennai",   LocalDate.of(2026, 11, 2),  2, 1200.0),
                new SaleOrder("O-4", "C-103", "Electronics", "West",  "Mumbai",    LocalDate.of(2026, 11, 9),  1, 8500.0),
                new SaleOrder("O-5", "C-104", "Apparel",     "North", "Delhi",     LocalDate.of(2026, 11, 18), 2, 2200.0),
                new SaleOrder("O-6", "C-102", "Electronics", "South", "Chennai",   LocalDate.of(2026, 12, 1),  1, 6400.0),
                new SaleOrder("O-7", "C-105", "Electronics", "West",  "Pune",      LocalDate.of(2026, 12, 1),  1, null),     // missing price -> DataQualityException
                new SaleOrder("O-8", "C-101", "Apparel",     "South", "Coimbatore",LocalDate.of(2026, 12, 1),  2, 1800.0)
        );

        List<String> dataQualityLog = new ArrayList<>();

        // Task 3: Catch DataQualityException inside sanitizeOrder while letting valid rows continue
        List<SaleOrder> validOrders = rawOrders.stream()
                .flatMap(order -> sanitizeOrder(order, dataQualityLog).stream())
                .collect(Collectors.toList());

        System.out.println("=== Data Quality Issues (Pipeline Continued) ===");
        dataQualityLog.forEach(System.out::println);

        System.out.println("\n=== 1a. Revenue per Category ===");
        System.out.println(revenuePerCategory(validOrders));

        System.out.println("\n=== 1b. Top 2 Customers ===");
        System.out.println(topNCustomers(validOrders, 2));

        System.out.println("\n=== 1c. Partition High (>=5000) vs Low (<5000) ===");
        Map<Boolean, List<SaleOrder>> partitioned = partitionByHighValue(validOrders, 5000.0);
        System.out.println("High value count: " + partitioned.get(true).size()
                + ", Low value count: " + partitioned.get(false).size());

        System.out.println("\n=== 1d. Month-Wise Sales ===");
        System.out.println(monthWiseSales(validOrders));

        System.out.println("\n=== 1e. Repeat Customers (>1 order) ===");
        System.out.println(repeatCustomers(validOrders));

        System.out.printf("%n=== 1f. Average Basket Value ===%n%.2f%n", averageBasketValue(validOrders));

        System.out.println("\n=== 2a. Region -> City -> Order Count ===");
        System.out.println(regionCityOrderCount(validOrders));

        System.out.println("\n=== 2b. Highest Single Order per Category (toMap merge) ===");
        System.out.println(highestOrderByCategoryWithMerge(validOrders));
    }
}
