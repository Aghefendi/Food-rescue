package com.foodrescue.app.shared.security;

import com.foodrescue.app.auth.service.TokenBlacklistService;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;

public class BlacklistedTokenValidator implements OAuth2TokenValidator<Jwt> {

    private static final OAuth2Error TOKEN_REVOKED = new OAuth2Error(
        "token_revoked", "Token has been revoked", null
    );

    private final TokenBlacklistService blacklistService;

    public BlacklistedTokenValidator(TokenBlacklistService blacklistService) {
        this.blacklistService = blacklistService;
    }

    @Override
    public OAuth2TokenValidatorResult validate(Jwt jwt) {
        String jti = jwt.getId();
        if (jti != null && blacklistService.isBlacklisted(jti)) {
            return OAuth2TokenValidatorResult.failure(TOKEN_REVOKED);
        }
        return OAuth2TokenValidatorResult.success();
    }
}
