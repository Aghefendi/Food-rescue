package com.foodrescue.app.payments.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

@Schema(description = "Initialize Iyzico checkout session")
public record PaymentInitRequest(
    @Schema(description = "Order to pay for", example = "101") @NotNull @Positive Long orderId,
    @Schema(description = "Customer user ID", example = "42") @NotNull @Positive Long customerUserId
) {
}
