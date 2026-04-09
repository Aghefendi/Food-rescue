package com.foodrescue.app.discovery.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Schema(description = "Nearby surprise bag listing")
public record DiscoveryBagResponse(
    @Schema(example = "10") Long id,
    @Schema(example = "5") Long storeId,
    @Schema(example = "Simit Sarayi Kadikoy") String storeDisplayName,
    @Schema(example = "Aksamustu Paketi") String title,
    @Schema(example = "Bakery") String category,
    @Schema(description = "Discounted sale price", example = "29.90") BigDecimal salePrice,
    @Schema(description = "Original estimated value", example = "80.00") BigDecimal estimatedRetailValue,
    @Schema(description = "Sale listing end time") OffsetDateTime saleEndAt,
    @Schema(description = "Pickup window start") OffsetDateTime pickupStartAt,
    @Schema(description = "Pickup window end") OffsetDateTime pickupEndAt,
    @Schema(description = "Distance from search point in meters", example = "350.5") double distanceMeters,
    @Schema(description = "Store latitude", example = "40.9906") Double storeLat,
    @Schema(description = "Store longitude", example = "29.0230") Double storeLng
) {
}
