package com.foodrescue.app.bags.dto;

import com.foodrescue.app.bags.domain.BatchStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Schema(description = "Surprise bag batch details")
public record BatchResponse(
    @Schema(example = "10") Long id,
    @Schema(example = "5") Long storeId,
    BatchStatus status,
    @Schema(example = "Aksamustu Paketi") String title,
    String description,
    @Schema(example = "29.90") BigDecimal salePrice,
    @Schema(example = "80.00") BigDecimal estimatedRetailValue,
    @Schema(example = "TRY") String currency,
    @Schema(description = "Total stock", example = "10") int stockTotal,
    @Schema(description = "Currently reserved", example = "3") int reservedQty,
    @Schema(description = "Successfully redeemed", example = "5") int redeemedQty,
    @Schema(description = "Cancelled orders", example = "1") int cancelledQty,
    OffsetDateTime pickupStartAt,
    OffsetDateTime pickupEndAt,
    OffsetDateTime saleEndAt,
    String foodSafetyDisclaimer,
    String allergenNote,
    @Schema(example = "7") Long createdBy,
    OffsetDateTime createdAt
) {
}
