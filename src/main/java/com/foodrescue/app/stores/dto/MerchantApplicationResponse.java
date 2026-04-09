package com.foodrescue.app.stores.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.OffsetDateTime;

@Schema(description = "Pending store application summary")
public record MerchantApplicationResponse(
    @Schema(example = "5") Long storeId,
    @Schema(example = "Simit Sarayi Kadikoy") String displayName,
    @Schema(example = "Istanbul") String city,
    @Schema(example = "Kadikoy") String district,
    OffsetDateTime createdAt
) {
}
