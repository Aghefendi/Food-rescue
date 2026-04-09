package com.foodrescue.app.notifications.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Device registration result")
public record DeviceRegistrationResponse(
    @Schema(example = "42") Long userId,
    String token,
    @Schema(example = "ANDROID") String platform,
    @Schema(description = "Whether the device token is active") boolean active
) {
}
