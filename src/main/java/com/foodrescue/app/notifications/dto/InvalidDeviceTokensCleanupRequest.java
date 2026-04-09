package com.foodrescue.app.notifications.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;

@Schema(description = "Deactivate invalid FCM device tokens")
public record InvalidDeviceTokensCleanupRequest(
    @Schema(description = "List of invalid FCM tokens to deactivate") @NotEmpty List<String> tokens
) {
}
