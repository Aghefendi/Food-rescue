package com.foodrescue.app.orders.dto;

import com.foodrescue.app.orders.domain.OrderStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.OffsetDateTime;

@Schema(description = "Order redeem confirmation")
public record RedeemOrderResponse(
    @Schema(example = "101") Long orderId,
    @Schema(example = "5") Long storeId,
    OrderStatus status,
    OffsetDateTime redeemedAt
) {
}
