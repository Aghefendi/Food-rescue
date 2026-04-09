package com.foodrescue.app.orders.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;

@Schema(description = "Daily sales summary for a merchant store")
public record MerchantDailySalesSummaryResponse(
    @Schema(example = "2026-04-09") LocalDate summaryDate,
    @Schema(example = "25") long totalOrders,
    @Schema(example = "20") long redeemedOrders,
    @Schema(example = "3") long cancelledOrExpiredOrders,
    @Schema(example = "2") long refundedOrders,
    @Schema(example = "598.00") BigDecimal grossRevenue,
    @Schema(example = "59.80") BigDecimal refundedRevenue,
    @Schema(example = "538.20") BigDecimal netRevenue
) {
}
