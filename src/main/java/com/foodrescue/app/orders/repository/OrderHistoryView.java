package com.foodrescue.app.orders.repository;

import com.foodrescue.app.orders.domain.OrderStatus;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

public record OrderHistoryView(
    Long orderId,
    Long batchId,
    Long storeId,
    OrderStatus status,
    BigDecimal unitPrice,
    String currency,
    OffsetDateTime createdAt,
    OffsetDateTime redeemedAt,
    OffsetDateTime cancelledAt
) {
}
