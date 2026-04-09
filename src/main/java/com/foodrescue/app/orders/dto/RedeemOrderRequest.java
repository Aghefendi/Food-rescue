package com.foodrescue.app.orders.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

@Schema(description = "Redeem order via pickup code or QR token")
public record RedeemOrderRequest(
    @Schema(description = "Store ID performing the redeem", example = "5") @NotNull @Positive Long storeId,
    @Schema(description = "6-digit pickup code", example = "A1B2C3") @Size(min = 6, max = 12) String pickupCode,
    @Schema(description = "HMAC-signed QR token from customer app") @Size(max = 1000) String pickupQrToken
) {
}
