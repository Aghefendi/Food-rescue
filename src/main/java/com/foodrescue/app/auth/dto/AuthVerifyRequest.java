package com.foodrescue.app.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "OTP verification request")
public record AuthVerifyRequest(
    @Schema(description = "Login session identifier from /auth/login", example = "lg_abc123")
    @NotBlank String loginId,
    @Schema(description = "6-digit OTP code", example = "123456")
    @NotBlank @Size(min = 6, max = 6) String otpCode
) {
}
