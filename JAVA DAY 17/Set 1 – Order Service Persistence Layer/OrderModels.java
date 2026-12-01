package com.hexaware.day17.set1;

import java.math.BigDecimal;
import java.time.Instant;

public record Order(
        Long orderId,
        String customerName,
        long productId,
        int quantity,
        String status,
        Instant createdAt
) {}

public record OrderSummary(
        long orderId,
        String customerName,
        String productName,
        int quantity,
        BigDecimal price,
        BigDecimal totalAmount,
        String status
) {}

public record PlaceOrderResult(
        Long orderId,
        String statusMessage
) {}
