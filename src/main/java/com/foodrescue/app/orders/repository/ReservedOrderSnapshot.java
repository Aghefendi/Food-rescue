package com.foodrescue.app.orders.repository;

import com.foodrescue.app.orders.domain.OrderStatus;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

public record ReservedOrderSnapshot(
    Long orderId,
    Long batchId,
    Long customerUserId,
    OrderStatus status,
    BigDecimal unitPrice,
    String currency,
    OffsetDateTime reserveExpiresAt
) {
}
