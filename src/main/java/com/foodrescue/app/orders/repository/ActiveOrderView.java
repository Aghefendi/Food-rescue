package com.foodrescue.app.orders.repository;

import com.foodrescue.app.orders.domain.OrderStatus;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

public record ActiveOrderView(
    Long orderId,
    Long batchId,
    Long storeId,
    OrderStatus status,
    BigDecimal unitPrice,
    String currency,
    OffsetDateTime pickupStartAt,
    OffsetDateTime pickupEndAt,
    String pickupCode
) {
}
