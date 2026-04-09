package com.foodrescue.app.auth.controller;

import com.foodrescue.app.auth.service.TokenBlacklistService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
@Tag(name = "Auth")
public class AuthLogoutController {

    private static final Logger log = LoggerFactory.getLogger(AuthLogoutController.class);

    private final TokenBlacklistService blacklistService;

    public AuthLogoutController(TokenBlacklistService blacklistService) {
        this.blacklistService = blacklistService;
    }

    @PostMapping("/logout")
    @Operation(summary = "Cikis yap — mevcut JWT'yi gecersiz kil")
    public ResponseEntity<Void> logout() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof Jwt jwt) {
            String jti = jwt.getId();
            if (jti != null) {
                Instant expiry = jwt.getExpiresAt();
                Duration ttl = expiry != null
                    ? Duration.between(Instant.now(), expiry)
                    : Duration.ofHours(1);
                if (!ttl.isNegative()) {
                    blacklistService.blacklist(jti, ttl);
                }
            }
            Long userId = jwt.getClaim("user_id");
            log.info("AUTH_LOGOUT: userId={}", userId);
        }
        return ResponseEntity.noContent().build();
    }
}
