package com.foodrescue.app.orders.repository;

import java.math.BigDecimal;

public record BatchPricingSnapshot(
    Long batchId,
    BigDecimal salePrice,
    String currency
) {
}
