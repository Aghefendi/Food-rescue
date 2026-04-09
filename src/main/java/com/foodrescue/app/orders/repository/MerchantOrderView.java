package com.foodrescue.app.orders.repository;

import com.foodrescue.app.orders.domain.OrderStatus;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

public record MerchantOrderView(
    Long orderId,
    Long batchId,
    Long storeId,
    Long customerUserId,
    OrderStatus status,
    BigDecimal unitPrice,
    String currency,
    OffsetDateTime pickupStartAt,
    OffsetDateTime pickupEndAt,
    OffsetDateTime createdAt,
    OffsetDateTime redeemedAt
) {
}
