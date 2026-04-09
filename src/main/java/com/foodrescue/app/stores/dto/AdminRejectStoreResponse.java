package com.foodrescue.app.stores.dto;

import com.foodrescue.app.stores.domain.StoreStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.OffsetDateTime;

@Schema(description = "Store rejection confirmation")
public record AdminRejectStoreResponse(
    @Schema(example = "5") Long storeId,
    StoreStatus merchantStatus,
    @Schema(example = "Incomplete documentation") String rejectionReason,
    OffsetDateTime rejectedAt
) {
}
