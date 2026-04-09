package com.foodrescue.app.notifications.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "User notification preferences")
public record NotificationPreferencesResponse(
    @Schema(example = "42") Long userId,
    @Schema(description = "Push when favorite stores publish new bags") boolean favoriteStorePushEnabled,
    @Schema(description = "Daily digest notifications") boolean digestEnabled
) {
}
