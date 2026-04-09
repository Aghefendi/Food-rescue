package com.foodrescue.app.payments.service;

import com.foodrescue.app.payments.domain.IyzicoCallbackStatus;

public record ProcessPaymentCallbackCommand(
    Long orderId,
    String idempotencyKey,
    String providerReference,
    IyzicoCallbackStatus status,
    String rawPayload,
    String signature
) {
}
