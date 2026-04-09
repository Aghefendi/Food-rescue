package com.foodrescue.app.auth.controller;

import com.foodrescue.app.auth.dto.AuthLoginRequest;
import com.foodrescue.app.auth.dto.AuthLoginResponse;
import com.foodrescue.app.auth.dto.AuthVerifyRequest;
import com.foodrescue.app.auth.dto.AuthVerifyResponse;
import com.foodrescue.app.auth.service.MockAuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@RequestMapping("/auth")
@Profile("!prod")
@ConditionalOnProperty(name = "security.auth.mock.enabled", havingValue = "true")
@Tag(name = "Auth", description = "Kimlik dogrulama (login/OTP verify)")
public class AuthController {

    private final MockAuthService mockAuthService;

    public AuthController(MockAuthService mockAuthService) {
        this.mockAuthService = mockAuthService;
    }

    @Operation(summary = "OTP kodu gonder")
    @SecurityRequirements
    @PostMapping("/login")
    public AuthLoginResponse login(@RequestBody @Valid AuthLoginRequest request) {
        return mockAuthService.login(request);
    }

    @Operation(summary = "OTP dogrula ve JWT token al")
    @SecurityRequirements
    @PostMapping("/verify")
    public AuthVerifyResponse verify(@RequestBody @Valid AuthVerifyRequest request) {
        return mockAuthService.verify(request);
    }
}
