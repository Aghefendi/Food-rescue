package com.foodrescue.app.stores.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Store rejection request")
public record AdminRejectStoreRequest(
    @Schema(description = "Rejection reason", example = "Incomplete documentation") @NotBlank @Size(max = 1000) String reason
) {
}
