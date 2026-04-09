package com.foodrescue.app.orders.repository;

import java.math.BigDecimal;
import java.time.LocalDate;

public record MerchantDailySalesSummaryView(
    LocalDate summaryDate,
    long totalOrders,
    long redeemedOrders,
    long cancelledOrExpiredOrders,
    long refundedOrders,
    BigDecimal grossRevenue,
    BigDecimal refundedRevenue
) {
}
