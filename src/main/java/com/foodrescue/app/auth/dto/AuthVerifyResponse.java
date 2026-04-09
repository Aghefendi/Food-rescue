package com.foodrescue.app.auth.dto;

import com.foodrescue.app.shared.security.ActorRole;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.Set;

@Schema(description = "JWT token response after successful OTP verification")
public record AuthVerifyResponse(
    @Schema(description = "JWT access token")
    String accessToken,
    @Schema(description = "Token type", example = "Bearer")
    String tokenType,
    @Schema(description = "Token TTL in seconds", example = "3600")
    long expiresInSeconds,
    @Schema(description = "Authenticated user ID", example = "42")
    Long userId,
    @Schema(description = "Granted roles")
    Set<ActorRole> roles
) {
}
