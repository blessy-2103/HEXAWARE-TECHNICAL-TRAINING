import java.time.LocalDate;
import java.util.*;
import java.util.function.*;
import java.util.stream.Collectors;

public class OrderValidationApp {

    static class Order {
        private final String orderId;
        private final double amount;
        private final String pincode;
        private final int availableStock;
        private final int requestedQty;
        private final LocalDate couponExpiry; // null if no coupon
        private final String paymentMode; // UPI, CARD, COD, NETBANKING

        public Order(String orderId, double amount, String pincode,
                     int availableStock, int requestedQty,
                     LocalDate couponExpiry, String paymentMode) {
            this.orderId = orderId;
            this.amount = amount;
            this.pincode = pincode;
            this.availableStock = availableStock;
            this.requestedQty = requestedQty;
            this.couponExpiry = couponExpiry;
            this.paymentMode = paymentMode;
        }

        public String getOrderId() { return orderId; }
        public double getAmount() { return amount; }
        public String getPincode() { return pincode; }
        public int getAvailableStock() { return availableStock; }
        public int getRequestedQty() { return requestedQty; }
        public LocalDate getCouponExpiry() { return couponExpiry; }
        public String getPaymentMode() { return paymentMode; }

        @Override
        public String toString() {
            return String.format("Order{id='%s', amt=%.2f, pin='%s', pay='%s'}",
                    orderId, amount, pincode, paymentMode);
        }
    }

    static class OrderNotFoundException extends RuntimeException {
        public OrderNotFoundException(String message) { super(message); }
    }

    public static void main(String[] args) {
        LocalDate today = LocalDate.of(2026, 12, 1);
        Set<String> allowedModes = Set.of("UPI", "CARD", "NETBANKING");

        // 1. Five Predicate<Order> rules
        Predicate<Order> positiveAmount = o -> o.getAmount() > 0;
        Predicate<Order> validPincode = o -> o.getPincode() != null && o.getPincode().matches("\\d{6}");
        Predicate<Order> stockAvailable = o -> o.getRequestedQty() > 0 && o.getAvailableStock() >= o.getRequestedQty();
        Predicate<Order> couponNotExpired = o -> o.getCouponExpiry() == null || !o.getCouponExpiry().isBefore(today);
        Predicate<Order> paymentModeAllowed = o -> allowedModes.contains(o.getPaymentMode());

        // 2. Combining predicates with and, or, negate
        Predicate<Order> standardValidOrder = positiveAmount
                .and(validPincode)
                .and(stockAvailable)
                .and(couponNotExpired)
                .and(paymentModeAllowed);

        Predicate<Order> highValueOrCod = positiveAmount.and(
                o -> o.getAmount() >= 5000 || "COD".equals(o.getPaymentMode())
        );

        Predicate<Order> invalidPincodeOrExpiredCoupon = validPincode.negate().or(couponNotExpired.negate());

        List<Order> orders = List.of(
                new Order("ORD-1", 1200.0, "641001", 10, 2, today.plusDays(5), "UPI"),
                new Order("ORD-2", -50.0,  "641002", 5,  1, today.plusDays(2), "CARD"),
                new Order("ORD-3", 2500.0, "12345",  8,  1, today.plusDays(3), "UPI"),
                new Order("ORD-4", 1800.0, "560001", 1,  3, today.plusDays(1), "CARD"),
                new Order("ORD-5", 3000.0, "400001", 6,  1, today.minusDays(1), "UPI"),
                new Order("ORD-6", 900.0,  "110001", 4,  1, null, "COD"),
                new Order("ORD-7", 7500.0, "600001", 3,  1, today.plusDays(10), "NETBANKING"),
                new Order("ORD-8", 450.0,  "500001", 2,  1, null, "UPI"),
                new Order("ORD-9", 6200.0, "641004", 5,  2, today.plusDays(7), "CARD"),
                new Order("ORD-10", 0.0,   "682001", 5,  1, null, "UPI")
        );

        List<Order> validOrders = orders.stream()
                .filter(standardValidOrder)
                .collect(Collectors.toList());
        System.out.println("Valid orders (" + validOrders.size() + "): " + validOrders);

        List<Order> flaggedOrders = orders.stream()
                .filter(invalidPincodeOrExpiredCoupon)
                .collect(Collectors.toList());
        System.out.println("Flagged (bad pin or expired coupon): " + flaggedOrders);

        // 3. Function, BiFunction, and UnaryOperator for payable amount & tax
        double gstRate = 0.18; // effectively final
        BiFunction<Double, Double, Double> applyTax = (base, rate) -> base + (base * rate);
        UnaryOperator<Double> applyPlatformFee = amount -> amount < 1000 ? amount + 49.0 : amount;
        Function<Order, Double> computePayable = order ->
                applyPlatformFee.apply(applyTax.apply(order.getAmount(), gstRate));

        validOrders.forEach(o ->
                System.out.printf("%s -> Payable (incl. 18%% GST & fee): ₹%.2f%n",
                        o.getOrderId(), computePayable.apply(o))
        );

        // 4. Optional lookup with map, orElse, orElseThrow
        String summary = findOrderById(orders, "ORD-1")
                .map(o -> o.getOrderId() + " (₹" + o.getAmount() + ")")
                .orElse("Order not found");
        System.out.println("Found: " + summary);

        Order fallback = findOrderById(orders, "ORD-999")
                .orElse(new Order("ORD-DEFAULT", 0.0, "000000", 0, 0, null, "NONE"));
        System.out.println("Fallback: " + fallback);

        try {
            findOrderById(orders, "ORD-999")
                    .orElseThrow(() -> new OrderNotFoundException("No order with ID ORD-999"));
        } catch (OrderNotFoundException ex) {
            System.out.println("Expected exception: " + ex.getMessage());
        }

        // 5. Anonymous inner class vs Lambda & effectively final capture
        int promoDiscount = 100; // never reassigned -> effectively final
        Comparator<Order> byAmountAnon = new Comparator<Order>() {
            @Override
            public int compare(Order a, Order b) {
                return Double.compare(a.getAmount() - promoDiscount, b.getAmount() - promoDiscount);
            }
        };
        Comparator<Order> byAmountLambda = (a, b) ->
                Double.compare(a.getAmount() - promoDiscount, b.getAmount() - promoDiscount);

        List<Order> sorted = new ArrayList<>(validOrders);
        sorted.sort(byAmountLambda);
        System.out.println("Sorted valid orders: " + sorted);
    }

    static Optional<Order> findOrderById(List<Order> orders, String id) {
        return orders.stream()
                .filter(o -> Objects.equals(o.getOrderId(), id))
                .findFirst();
    }
}
