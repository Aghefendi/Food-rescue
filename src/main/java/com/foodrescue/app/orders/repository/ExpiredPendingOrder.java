package com.foodrescue.app.orders.repository;

public record ExpiredPendingOrder(
    Long orderId,
    Long batchId
) {
}
