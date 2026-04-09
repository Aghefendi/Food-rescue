package com.foodrescue.app.payments.service;

public record InitPaymentCommand(
    Long orderId,
    Long customerUserId,
    String idempotencyKey
) {
}
