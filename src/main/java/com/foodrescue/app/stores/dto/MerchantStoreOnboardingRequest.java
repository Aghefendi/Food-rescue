package com.foodrescue.app.stores.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;

@Schema(description = "New store onboarding application")
public record MerchantStoreOnboardingRequest(
    @Schema(example = "7") @NotNull @Positive Long merchantUserId,
    @Schema(example = "Simit Sarayi A.S.") @NotBlank @Size(max = 150) String legalName,
    @Schema(example = "Simit Sarayi Kadikoy") @NotBlank @Size(max = 120) String displayName,
    @Schema(example = "Bakery") @NotBlank @Size(max = 80) String category,
    @Schema(example = "+100551234567") @NotBlank @Pattern(regexp = "^\\+?[1-9][0-9]{7,14}$", message = "phone must be a valid E.164 format") String phone,
    @Schema(example = "Kadikoy Mah. No:12") @NotBlank @Size(max = 255) String addressLine,
    @Schema(example = "Kadikoy") @NotBlank @Size(max = 80) String district,
    @Schema(example = "Istanbul") @NotBlank @Size(max = 80) String city,
    @Schema(example = "Magazadan teslim alinir") @NotBlank @Size(max = 500) String pickupPolicyText,
    @Schema(description = "Weekly pickup time slots") List<@Valid PickupSlotRequest> pickupSlots
) {
}
