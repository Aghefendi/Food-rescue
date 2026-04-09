package com.foodrescue.app.payments.dto;

import com.foodrescue.app.payments.domain.PaymentAttemptStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.OffsetDateTime;

@Schema(description = "Checkout session with redirect URL")
public record PaymentInitResponse(
    @Schema(example = "201") Long paymentAttemptId,
    @Schema(example = "101") Long orderId,
    @Schema(example = "IYZICO") String provider,
    PaymentAttemptStatus paymentStatus,
    @Schema(description = "Redirect customer to this URL to complete payment") String checkoutUrl,
    @Schema(description = "Must complete payment before this time") OffsetDateTime reserveExpiresAt
) {
}
