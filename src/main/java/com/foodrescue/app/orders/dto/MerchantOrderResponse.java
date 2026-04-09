package com.foodrescue.app.orders.dto;

import com.foodrescue.app.orders.domain.OrderStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Schema(description = "Order details visible to the merchant")
public record MerchantOrderResponse(
    @Schema(example = "101") Long orderId,
    @Schema(example = "10") Long batchId,
    @Schema(example = "5") Long storeId,
    @Schema(example = "42") Long customerUserId,
    OrderStatus status,
    @Schema(example = "29.90") BigDecimal unitPrice,
    @Schema(example = "TRY") String currency,
    OffsetDateTime pickupStartAt,
    OffsetDateTime pickupEndAt,
    OffsetDateTime createdAt,
    OffsetDateTime redeemedAt
) {
}
