package com.foodrescue.app.stores.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.DayOfWeek;

@Schema(description = "Pickup time slot")
public record PickupSlotResponse(
    @Schema(example = "1") Long id,
    @Schema(example = "MONDAY") DayOfWeek dayOfWeek,
    @Schema(example = "17:00") String startTime,
    @Schema(example = "19:00") String endTime
) {
}
