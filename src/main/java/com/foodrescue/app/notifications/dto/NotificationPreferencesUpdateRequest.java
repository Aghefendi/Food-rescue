package com.foodrescue.app.notifications.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Update notification preferences")
public record NotificationPreferencesUpdateRequest(
    @Schema(description = "Enable push for favorite store updates") @NotNull Boolean favoriteStorePushEnabled,
    @Schema(description = "Enable daily digest") @NotNull Boolean digestEnabled
) {
}
