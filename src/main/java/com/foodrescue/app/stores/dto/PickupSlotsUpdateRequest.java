package com.foodrescue.app.stores.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;

@Schema(description = "Replace all pickup slots for a store")
public record PickupSlotsUpdateRequest(
    @Schema(description = "New pickup slot list (replaces all existing)") @NotEmpty List<@Valid PickupSlotRequest> slots
) {
}
