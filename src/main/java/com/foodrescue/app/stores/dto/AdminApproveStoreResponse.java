package com.foodrescue.app.stores.dto;

import com.foodrescue.app.stores.domain.StoreStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.OffsetDateTime;

@Schema(description = "Store approval confirmation")
public record AdminApproveStoreResponse(
    @Schema(example = "5") Long storeId,
    StoreStatus merchantStatus,
    OffsetDateTime approvedAt
) {
}
