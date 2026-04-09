package com.foodrescue.app.notifications.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Favorite store toggle result")
public record FavoriteStoreResponse(
    @Schema(example = "42") Long customerUserId,
    @Schema(example = "5") Long storeId,
    @Schema(description = "Current favorite status") boolean favorited
) {
}
