package com.foodrescue.app.orders.dto;

import com.foodrescue.app.orders.domain.OrderStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Schema(description = "Past order record")
public record OrderHistoryResponse(
    @Schema(example = "101") Long orderId,
    @Schema(example = "10") Long batchId,
    @Schema(example = "5") Long storeId,
    OrderStatus status,
    @Schema(example = "29.90") BigDecimal unitPrice,
    @Schema(example = "TRY") String currency,
    OffsetDateTime createdAt,
    OffsetDateTime redeemedAt,
    OffsetDateTime cancelledAt
) {
}
