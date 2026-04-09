package com.foodrescue.app.notifications.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

@Schema(description = "Register a push notification device")
public record DeviceRegistrationRequest(
    @Schema(example = "42") @NotNull @Positive Long userId,
    @Schema(description = "FCM device token") @NotBlank @Size(max = 512) String token,
    @Schema(description = "Device platform", example = "ANDROID") @NotBlank String platform
) {
}
