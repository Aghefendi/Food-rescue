package com.foodrescue.app.stores.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.time.DayOfWeek;

@Schema(description = "Weekly pickup time slot")
public record PickupSlotRequest(
    @Schema(example = "MONDAY") @NotNull DayOfWeek dayOfWeek,
    @Schema(description = "Start time (HH:mm)", example = "17:00") @NotBlank @Pattern(regexp = "^([01]\\d|2[0-3]):[0-5]\\d$", message = "startTime must be HH:mm") String startTime,
    @Schema(description = "End time (HH:mm)", example = "19:00") @NotBlank @Pattern(regexp = "^([01]\\d|2[0-3]):[0-5]\\d$", message = "endTime must be HH:mm") String endTime
) {
}
