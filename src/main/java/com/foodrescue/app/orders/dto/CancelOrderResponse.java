package com.foodrescue.app.orders.dto;

import com.foodrescue.app.orders.domain.OrderStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.OffsetDateTime;

@Schema(description = "Order cancellation confirmation")
public record CancelOrderResponse(
    @Schema(example = "101") Long orderId,
    @Schema(description = "Status before cancellation") OrderStatus previousStatus,
    @Schema(description = "New status (CANCELLED)") OrderStatus status,
    OffsetDateTime cancelledAt
) {
}
