package com.foodrescue.app.orders.repository;

public record NoShowOrder(
    Long orderId,
    Long batchId
) {
}
