package com.foodrescue.app.shared.config;

import com.foodrescue.app.auth.service.TokenBlacklistService;
import com.foodrescue.app.shared.security.BlacklistedTokenValidator;
import com.foodrescue.app.shared.security.RateLimitFilter;
import com.foodrescue.app.shared.security.RoleGuardFilter;
import org.springframework.beans.factory.ObjectProvider;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;
import org.springframework.util.StringUtils;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(
        HttpSecurity http,
        RoleGuardFilter roleGuardFilter,
        RateLimitFilter rateLimitFilter
    ) throws Exception {
        http.cors(Customizer.withDefaults());
        http.csrf(AbstractHttpConfigurer::disable);
        http.httpBasic(AbstractHttpConfigurer::disable);
        http.formLogin(AbstractHttpConfigurer::disable);
        http.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
        http.oauth2ResourceServer(oauth2 -> oauth2.jwt(Customizer.withDefaults()));
        http.headers(headers -> headers
            .contentSecurityPolicy(csp -> csp
                .policyDirectives("default-src 'none'; frame-ancestors 'none'; base-uri 'none'; form-action 'none'"))
            .referrerPolicy(referrer -> referrer.policy(ReferrerPolicy.NO_REFERRER))
            .httpStrictTransportSecurity(Customizer.withDefaults())
            .frameOptions(frame -> frame.deny())
            .permissionsPolicy(permissions -> permissions.policy("camera=(), microphone=(), geolocation=()"))
        );
        http.authorizeHttpRequests(auth -> auth
            .requestMatchers(
                "/auth/login",
                "/auth/verify",
                "/auth/firebase",
                "/actuator/health",
                "/actuator/info",
                "/v1/bags/nearby",
                "/v1/stores/*",
                "/v1/payments/iyzico/callback"
            ).permitAll()
            .anyRequest().authenticated()
        );
        http.addFilterAfter(roleGuardFilter, BearerTokenAuthenticationFilter.class);
        http.addFilterAfter(rateLimitFilter, RoleGuardFilter.class);
        return http.build();
    }

    @Bean
    public JwtDecoder jwtDecoder(
        @Value("${security.auth.jwt-secret}") String jwtSecret,
        @Value("${security.auth.jwt-issuer:}") String jwtIssuer,
        @Value("${security.auth.jwt-audience:}") String jwtAudience,
        ObjectProvider<TokenBlacklistService> tokenBlacklistServiceProvider
    ) {
        if (!StringUtils.hasText(jwtSecret) || jwtSecret.length() < 64) {
            throw new IllegalStateException("security.auth.jwt-secret must be at least 64 characters");
        }

        SecretKey secretKey = new SecretKeySpec(jwtSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        NimbusJwtDecoder jwtDecoder = NimbusJwtDecoder.withSecretKey(secretKey)
            .macAlgorithm(MacAlgorithm.HS256)
            .build();

        List<OAuth2TokenValidator<Jwt>> validators = new ArrayList<>();
        validators.add(JwtValidators.createDefault());

        if (StringUtils.hasText(jwtIssuer)) {
            validators.add(JwtValidators.createDefaultWithIssuer(jwtIssuer));
        }

        if (StringUtils.hasText(jwtAudience)) {
            validators.add(new JwtClaimValidator<List<String>>(
                "aud",
                aud -> aud != null && aud.contains(jwtAudience)
            ));
        }

        TokenBlacklistService blacklistService = tokenBlacklistServiceProvider.getIfAvailable();
        if (blacklistService != null) {
            validators.add(new BlacklistedTokenValidator(blacklistService));
        }

        jwtDecoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(validators));
        return jwtDecoder;
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource(
        @Value("${security.cors.allowed-origins:}") List<String> allowedOrigins
    ) {
        List<String> normalizedAllowedOrigins = allowedOrigins == null
            ? List.of()
            : allowedOrigins.stream().map(String::trim).filter(StringUtils::hasText).toList();

        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(normalizedAllowedOrigins);
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of(
            "Authorization",
            "Content-Type",
            "Idempotency-Key",
            "X-Iyzico-Signature",
            "X-Request-Id",
            "X-Correlation-Id"
        ));
        configuration.setExposedHeaders(List.of("X-Request-Id", "X-Correlation-Id"));
        configuration.setAllowCredentials(false);
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
