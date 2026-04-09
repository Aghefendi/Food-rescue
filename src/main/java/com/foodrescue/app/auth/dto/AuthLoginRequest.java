package com.foodrescue.app.auth.dto;

import com.foodrescue.app.shared.security.ActorRole;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import java.util.Set;

@Schema(description = "OTP login request")
public record AuthLoginRequest(
    @Schema(description = "Phone number in E.164 format", example = "+100551234567")
    @NotBlank
    @Pattern(regexp = "^\\+?[1-9][0-9]{7,14}$", message = "phoneE164 must be a valid E.164 phone number")
    String phoneE164,
    @Schema(description = "User ID for existing users", example = "42")
    @Positive
    Long userId,
    @Schema(description = "Roles to assign on login")
    Set<ActorRole> roles
) {
}
