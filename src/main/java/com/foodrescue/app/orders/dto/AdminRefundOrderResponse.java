package com.foodrescue.app.orders.dto;

import com.foodrescue.app.orders.domain.OrderStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.OffsetDateTime;

@Schema(description = "Admin refund confirmation")
public record AdminRefundOrderResponse(
    @Schema(example = "101") Long orderId,
    OrderStatus previousStatus,
    OrderStatus status,
    @Schema(description = "Iyzico refund status", example = "SUCCESS") String refundStatus,
    @Schema(example = "Customer complaint") String reason,
    OffsetDateTime refundedAt
) {
}
