package com.foodrescue.app.orders.repository;

import com.foodrescue.app.orders.domain.OrderStatus;

public record RefundCandidate(
    Long orderId,
    Long batchId,
    OrderStatus status,
    String refundStatus
) {
}
