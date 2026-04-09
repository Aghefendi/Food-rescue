package com.foodrescue.app.payments.repository;

import com.foodrescue.app.payments.domain.PaymentAttemptStatus;
import java.time.OffsetDateTime;

public record PaymentWebhookRecordSnapshot(
    Long paymentAttemptId,
    Long orderId,
    String provider,
    String providerReference,
    String idempotencyKey,
    PaymentAttemptStatus status,
    String rawCallbackPayload,
    OffsetDateTime createdAt,
    OffsetDateTime finalizedAt
) {
}
