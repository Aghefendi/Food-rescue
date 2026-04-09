package com.foodrescue.app.orders.dto;

import com.foodrescue.app.orders.domain.OrderStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Schema(description = "Reservation confirmation with payment deadline")
public record ReserveOrderResponse(
    @Schema(description = "Created order ID", example = "101") Long orderId,
    @Schema(description = "Reserved batch ID", example = "10") Long batchId,
    @Schema(description = "Customer user ID", example = "42") Long customerUserId,
    @Schema(description = "Order status") OrderStatus status,
    @Schema(description = "Unit price", example = "29.90") BigDecimal unitPrice,
    @Schema(description = "Currency code", example = "TRY") String currency,
    @Schema(description = "Reservation expiry — must pay before this time") OffsetDateTime reserveExpiresAt
) {
}
