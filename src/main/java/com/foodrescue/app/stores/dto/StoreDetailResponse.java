package com.foodrescue.app.stores.dto;

import com.foodrescue.app.stores.domain.StoreStatus;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Public store details")
public record StoreDetailResponse(
    @Schema(example = "5") Long id,
    @Schema(example = "Simit Sarayi Kadikoy") String displayName,
    @Schema(example = "Bakery") String category,
    @Schema(example = "+100551234567") String phone,
    @Schema(example = "Kadikoy Mah. No:12") String addressLine,
    @Schema(example = "Kadikoy") String district,
    @Schema(example = "Istanbul") String city,
    StoreStatus merchantStatus,
    String pickupPolicyText
) {
}
