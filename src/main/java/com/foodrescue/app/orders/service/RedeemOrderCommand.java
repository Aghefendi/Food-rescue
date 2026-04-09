package com.foodrescue.app.orders.service;

public record RedeemOrderCommand(
    Long storeId,
    String pickupCode,
    String pickupQrToken
) {
}
