package com.foodrescue.app.auth.controller;

import com.foodrescue.app.auth.dto.AuthVerifyResponse;
import com.foodrescue.app.auth.service.TokenRefreshService;
import com.foodrescue.app.shared.security.ActorClaims;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
@Tag(name = "Auth", description = "Token yenileme")
public class TokenRefreshController {

    private final TokenRefreshService tokenRefreshService;

    public TokenRefreshController(TokenRefreshService tokenRefreshService) {
        this.tokenRefreshService = tokenRefreshService;
    }

    @Operation(summary = "Mevcut JWT ile yeni token al (rol degisikligi sonrasi)")
    @PostMapping("/refresh")
    public AuthVerifyResponse refresh() {
        Long userId = ActorClaims.resolveActorUserId(
            SecurityContextHolder.getContext().getAuthentication()
        );
        return tokenRefreshService.refresh(userId);
    }
}
