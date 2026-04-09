package com.foodrescue.app.orders.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

@Schema(description = "Reserve a surprise bag for purchase")
public record ReserveOrderRequest(
    @Schema(description = "Batch ID to reserve", example = "10") @NotNull @Positive Long batchId,
    @Schema(description = "Customer user ID", example = "42") @NotNull @Positive Long customerUserId
) {
}
