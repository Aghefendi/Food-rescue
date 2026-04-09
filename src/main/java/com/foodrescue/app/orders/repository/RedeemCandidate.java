package com.foodrescue.app.orders.repository;

import com.foodrescue.app.orders.domain.OrderStatus;
import java.time.OffsetDateTime;

public record RedeemCandidate(
    Long orderId,
    Long batchId,
    Long storeId,
    OrderStatus status,
    String pickupCode,
    OffsetDateTime pickupStartAt,
    OffsetDateTime pickupEndAt
) {
}
