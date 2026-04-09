package com.foodrescue.app.orders.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Admin refund request")
public record AdminRefundOrderRequest(
    @Schema(description = "Refund reason", example = "Customer complaint — bag quality") @NotBlank @Size(max = 255) String reason
) {
}
