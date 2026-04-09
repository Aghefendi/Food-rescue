package com.foodrescue.app.payments.dto;

import com.foodrescue.app.payments.domain.IyzicoCallbackStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

@Schema(description = "Iyzico payment webhook callback payload")
public record IyzicoCallbackRequest(
    @Schema(example = "101") @Positive Long orderId,
    @Schema(description = "Idempotency key to prevent duplicate processing") @NotBlank String idempotencyKey,
    @Schema(description = "Iyzico transaction reference") @NotBlank String providerReference,
    @NotNull IyzicoCallbackStatus status,
    @Schema(description = "Raw JSON payload from Iyzico") String rawPayload
) {
}
