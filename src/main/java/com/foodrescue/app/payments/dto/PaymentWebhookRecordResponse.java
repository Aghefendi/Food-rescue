package com.foodrescue.app.payments.dto;

import com.foodrescue.app.payments.domain.PaymentAttemptStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.OffsetDateTime;

@Schema(description = "Payment webhook audit record")
public record PaymentWebhookRecordResponse(
    @Schema(example = "201") Long paymentAttemptId,
    @Schema(example = "101") Long orderId,
    @Schema(example = "IYZICO") String provider,
    String providerReference,
    String idempotencyKey,
    PaymentAttemptStatus paymentStatus,
    @Schema(description = "Whether Iyzico callback was received") boolean callbackReceived,
    OffsetDateTime createdAt,
    OffsetDateTime finalizedAt
) {
}
