package com.foodrescue.app.notifications.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Cleanup result")
public record InvalidDeviceTokensCleanupResponse(
    @Schema(description = "Number of tokens deactivated", example = "3") int deactivatedCount
) {
}
