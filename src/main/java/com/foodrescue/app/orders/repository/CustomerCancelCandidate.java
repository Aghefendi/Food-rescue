package com.foodrescue.app.orders.repository;

import com.foodrescue.app.orders.domain.OrderStatus;
import java.time.OffsetDateTime;

public record CustomerCancelCandidate(
    Long orderId,
    Long batchId,
    OrderStatus status,
    OffsetDateTime pickupStartAt,
    OffsetDateTime cancelledAt
) {
}
