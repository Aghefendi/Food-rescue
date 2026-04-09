package com.foodrescue.app.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "Firebase authentication request")
public record FirebaseAuthRequest(
    @Schema(description = "Firebase ID token from client SDK")
    @NotBlank(message = "Firebase ID token is required")
    String idToken
) {
}
