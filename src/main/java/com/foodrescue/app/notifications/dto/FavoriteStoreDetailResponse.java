package com.foodrescue.app.notifications.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.OffsetDateTime;

@Schema(description = "Favorite store with details")
public record FavoriteStoreDetailResponse(
    @Schema(example = "5") Long storeId,
    @Schema(example = "Simit Sarayi Kadikoy") String displayName,
    @Schema(example = "Bakery") String category,
    @Schema(example = "Istanbul") String city,
    @Schema(example = "Kadikoy") String district,
    OffsetDateTime createdAt
) {
}
