package com.foodrescue.app.consents.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

@Schema(description = "Record KVKK consent")
public record RecordConsentRequest(
    @Schema(example = "42") @NotNull @Positive Long userId,
    @Schema(description = "Consent category", example = "MARKETING_EMAILS") @NotBlank @Size(max = 80) String consentType,
    @Schema(description = "Whether consent is granted") @NotNull Boolean granted,
    @Schema(description = "Version of legal text shown", example = "v2.1") @NotBlank @Size(max = 40) String legalTextVersion
) {
}
