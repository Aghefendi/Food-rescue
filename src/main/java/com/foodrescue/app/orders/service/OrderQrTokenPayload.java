package com.foodrescue.app.orders.service;

record OrderQrTokenPayload(
    Long orderId,
    String pickupCode
) {
}
