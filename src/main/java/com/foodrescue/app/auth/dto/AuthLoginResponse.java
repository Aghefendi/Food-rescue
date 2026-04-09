package com.foodrescue.app.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.OffsetDateTime;

@Schema(description = "OTP login response with verification hint")
public record AuthLoginResponse(
    @Schema(description = "Login session identifier", example = "lg_abc123")
    String loginId,
    @Schema(description = "Masked OTP hint for the user", example = "****56")
    String otpHint,
    @Schema(description = "OTP expiration timestamp")
    OffsetDateTime expiresAt,
    @Schema(description = "Human-readable status message", example = "OTP sent successfully")
    String message
) {
}
