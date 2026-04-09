package com.foodrescue.app.payments.repository;

import com.foodrescue.app.orders.domain.OrderStatus;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

public record OrderPaymentSnapshot(
    Long orderId,
    Long batchId,
    Long customerUserId,
    OrderStatus status,
    BigDecimal unitPrice,
    String currency,
    OffsetDateTime reserveExpiresAt
) {
}
