package com.foodrescue.app.auth.service;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.foodrescue.app.shared.security.ActorRole;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class JwtTokenGenerator {

    private static final Duration ACCESS_TOKEN_TTL = Duration.ofHours(1);

    private final String jwtSecret;
    private final Clock clock;

    @Autowired
    public JwtTokenGenerator(
        @Value("${security.auth.jwt-secret}") String jwtSecret
    ) {
        this.jwtSecret = jwtSecret;
        this.clock = Clock.systemUTC();
    }

    /** Test-only constructor with custom clock. */
    JwtTokenGenerator(String jwtSecret, Clock clock) {
        this.jwtSecret = jwtSecret;
        this.clock = clock;
    }

    public Duration getAccessTokenTtl() {
        return ACCESS_TOKEN_TTL;
    }

    public String generate(Long userId, Set<ActorRole> roles) {
        Instant issuedAt = clock.instant();
        Instant expiresAt = issuedAt.plus(ACCESS_TOKEN_TTL);

        JWTClaimsSet claims = new JWTClaimsSet.Builder()
            .jwtID(UUID.randomUUID().toString())
            .subject(String.valueOf(userId))
            .issueTime(Date.from(issuedAt))
            .expirationTime(Date.from(expiresAt))
            .claim("user_id", userId)
            .claim("roles", roles.stream().map(Enum::name).toList())
            .build();

        SignedJWT signedJwt = new SignedJWT(
            new JWSHeader.Builder(JWSAlgorithm.HS256)
                .type(JOSEObjectType.JWT)
                .build(),
            claims
        );

        try {
            signedJwt.sign(new MACSigner(jwtSecret.getBytes(StandardCharsets.UTF_8)));
            return signedJwt.serialize();
        } catch (JOSEException ex) {
            throw new IllegalStateException("Failed to generate JWT", ex);
        }
    }
}
