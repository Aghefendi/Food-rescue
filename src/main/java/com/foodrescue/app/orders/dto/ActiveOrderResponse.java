package com.foodrescue.app.orders.dto;

import com.foodrescue.app.orders.domain.OrderStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Schema(description = "Active order with pickup details")
public record ActiveOrderResponse(
    @Schema(description = "Order ID", example = "101") Long orderId,
    @Schema(description = "Batch ID", example = "10") Long batchId,
    @Schema(description = "Store ID", example = "5") Long storeId,
    @Schema(description = "Current order status") OrderStatus status,
    @Schema(description = "Unit price", example = "29.90") BigDecimal unitPrice,
    @Schema(description = "Currency code", example = "TRY") String currency,
    @Schema(description = "Pickup window start") OffsetDateTime pickupStartAt,
    @Schema(description = "Pickup window end") OffsetDateTime pickupEndAt,
    @Schema(description = "Grace period end for no-show") OffsetDateTime pickupGraceEndsAt,
    @Schema(description = "6-digit pickup code shown to merchant", example = "A1B2C3") String pickupCode,
    @Schema(description = "HMAC-signed QR token for merchant scanning") String pickupQrToken
) {
}
