package com.foodrescue.app.shared.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import jakarta.annotation.PostConstruct;

/**
 * Fail-fast guard: prevents application startup if mock auth is accidentally
 * enabled in production profile.
 */
@Configuration
@Profile("prod")
public class MockAuthGuard {

    private static final Logger log = LoggerFactory.getLogger(MockAuthGuard.class);

    @Value("${security.auth.mock.enabled:false}")
    private boolean mockEnabled;

    @PostConstruct
    void validate() {
        if (mockEnabled) {
            throw new IllegalStateException(
                "FATAL: security.auth.mock.enabled=true in 'prod' profile. "
                + "Mock auth must NEVER run in production. "
                + "Set security.auth.mock.enabled=false or remove it."
            );
        }
        log.info("SECURITY_CHECK: Mock auth is disabled in production (OK)");
    }
}
