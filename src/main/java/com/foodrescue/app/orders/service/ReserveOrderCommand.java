package com.foodrescue.app.orders.service;

public record ReserveOrderCommand(
    Long batchId,
    Long customerUserId,
    String idempotencyKey
) {
}
