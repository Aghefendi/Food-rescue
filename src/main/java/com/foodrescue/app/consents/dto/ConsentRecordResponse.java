package com.foodrescue.app.consents.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.OffsetDateTime;

@Schema(description = "Consent record")
public record ConsentRecordResponse(
    @Schema(example = "1") Long id,
    @Schema(example = "42") Long userId,
    @Schema(example = "MARKETING_EMAILS") String consentType,
    boolean granted,
    @Schema(example = "v2.1") String legalTextVersion,
    OffsetDateTime grantedAt
) {
}
