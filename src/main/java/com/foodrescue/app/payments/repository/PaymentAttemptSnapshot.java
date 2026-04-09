package com.foodrescue.app.payments.repository;

import com.foodrescue.app.payments.domain.PaymentAttemptStatus;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

public record PaymentAttemptSnapshot(
    Long paymentAttemptId,
    Long orderId,
    String provider,
    String providerReference,
    String idempotencyKey,
    PaymentAttemptStatus status,
    BigDecimal amount,
    String currency,
    OffsetDateTime createdAt,
    OffsetDateTime finalizedAt
) {
}
