package com.foodrescue.app.stores.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

@Schema(description = "Update store profile")
public record MerchantStoreUpdateRequest(
    @Schema(example = "+100551234567") @NotBlank @Pattern(regexp = "^\\+?[1-9][0-9]{7,14}$", message = "phone must be a valid E.164 format") String phone,
    @Schema(example = "Kadikoy Mah. No:12") @NotBlank String addressLine,
    @Schema(example = "Kadikoy") @NotBlank String district,
    @Schema(example = "Istanbul") @NotBlank String city,
    @NotBlank String pickupPolicyText
) {
}
