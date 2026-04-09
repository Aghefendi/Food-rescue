package com.foodrescue.app.stores.dto;

import com.foodrescue.app.stores.domain.StoreStatus;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Store onboarding result")
public record MerchantOnboardingResponse(
    @Schema(example = "5") Long storeId,
    StoreStatus merchantStatus,
    @Schema(example = "Application submitted for review") String message
) {
}
