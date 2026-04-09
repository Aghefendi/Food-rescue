package com.foodrescue.app.auth.service;

import com.foodrescue.app.auth.domain.User;
import com.foodrescue.app.auth.dto.AuthLoginRequest;
import com.foodrescue.app.auth.dto.AuthLoginResponse;
import com.foodrescue.app.auth.dto.AuthVerifyRequest;
import com.foodrescue.app.auth.dto.AuthVerifyResponse;
import com.foodrescue.app.auth.repository.UserRepository;
import com.foodrescue.app.shared.exception.ResourceNotFoundException;
import com.foodrescue.app.shared.exception.UnauthorizedException;
import com.foodrescue.app.shared.security.ActorRole;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Profile("!prod")
@ConditionalOnProperty(name = "security.auth.mock.enabled", havingValue = "true")
public class MockAuthService {

    private static final Logger log = LoggerFactory.getLogger(MockAuthService.class);
    private static final Duration LOGIN_WINDOW = Duration.ofMinutes(5);
    private static final int MAX_OTP_ATTEMPTS = 5;
    private static final Duration OTP_LOCKOUT_WINDOW = Duration.ofMinutes(15);

    private final boolean enabled;
    private final String fixedOtpCode;
    private final Clock clock;
    private final Map<String, PendingLogin> pendingLogins;
    private final UserRepository userRepository;
    private final JwtTokenGenerator tokenGenerator;
    private final Cache<String, AtomicInteger> otpAttemptsByPhone;

    @Autowired
    public MockAuthService(
        @Value("${security.auth.mock.enabled:false}") boolean enabled,
        @Value("${security.auth.mock.fixed-otp:000000}") String fixedOtpCode,
        UserRepository userRepository,
        JwtTokenGenerator tokenGenerator
    ) {
        this(enabled, fixedOtpCode, Clock.systemUTC(), new ConcurrentHashMap<>(), userRepository, tokenGenerator);
    }

    MockAuthService(
        boolean enabled,
        String fixedOtpCode,
        Clock clock,
        Map<String, PendingLogin> pendingLogins,
        UserRepository userRepository,
        JwtTokenGenerator tokenGenerator
    ) {
        this.enabled = enabled;
        this.fixedOtpCode = fixedOtpCode;
        this.clock = clock;
        this.pendingLogins = pendingLogins;
        this.userRepository = userRepository;
        this.tokenGenerator = tokenGenerator;
        this.otpAttemptsByPhone = Caffeine.newBuilder()
            .maximumSize(10_000)
            .expireAfterWrite(OTP_LOCKOUT_WINDOW)
            .build();
    }

    public AuthLoginResponse login(AuthLoginRequest request) {
        ensureEnabled();

        String normalizedPhone = PhoneUtils.normalize(request.phoneE164());
        Set<ActorRole> roles = normalizeRoles(request.roles());

        OffsetDateTime now = OffsetDateTime.now(clock);
        OffsetDateTime expiresAt = now.plus(LOGIN_WINDOW);
        String loginId = UUID.randomUUID().toString();

        pendingLogins.put(loginId, new PendingLogin(normalizedPhone, roles, expiresAt));

        return new AuthLoginResponse(
            loginId,
            fixedOtpCode,
            expiresAt,
            "OTP generated for mock login"
        );
    }

    @Transactional
    public AuthVerifyResponse verify(AuthVerifyRequest request) {
        ensureEnabled();

        PendingLogin pendingLogin = pendingLogins.remove(request.loginId());
        OffsetDateTime now = OffsetDateTime.now(clock);
        if (pendingLogin == null || !pendingLogin.expiresAt().isAfter(now)) {
            log.warn("AUTH_VERIFY_FAILED: expired or invalid loginId={}", request.loginId());
            throw new UnauthorizedException("Login session expired or invalid");
        }

        // Per-phone brute-force protection
        AtomicInteger attempts = otpAttemptsByPhone.get(pendingLogin.phoneE164(), k -> new AtomicInteger(0));
        if (attempts.get() >= MAX_OTP_ATTEMPTS) {
            log.warn("AUTH_OTP_LOCKOUT: phone={} locked out after {} failed attempts",
                PhoneUtils.mask(pendingLogin.phoneE164()), MAX_OTP_ATTEMPTS);
            throw new UnauthorizedException("Too many failed attempts. Try again later.");
        }

        String normalizedOtp = request.otpCode() == null ? "" : request.otpCode().trim();
        if (!fixedOtpCode.equals(normalizedOtp)) {
            int count = attempts.incrementAndGet();
            log.warn("AUTH_VERIFY_FAILED: invalid OTP for phone={}, attempt={}/{}",
                PhoneUtils.mask(pendingLogin.phoneE164()), count, MAX_OTP_ATTEMPTS);
            throw new UnauthorizedException("Invalid verification code");
        }

        // Reset attempts on success
        otpAttemptsByPhone.invalidate(pendingLogin.phoneE164());

        User user = findOrCreateUser(pendingLogin.phoneE164(), pendingLogin.roles());
        Set<ActorRole> effectiveRoles = Set.of(ActorRole.valueOf(user.getRole()));
        String accessToken = tokenGenerator.generate(user.getId(), effectiveRoles);

        log.info("AUTH_LOGIN_SUCCESS: userId={}, phone={}", user.getId(), PhoneUtils.mask(pendingLogin.phoneE164()));

        return new AuthVerifyResponse(
            accessToken,
            "Bearer",
            tokenGenerator.getAccessTokenTtl().toSeconds(),
            user.getId(),
            effectiveRoles
        );
    }

    private User findOrCreateUser(String phoneE164, Set<ActorRole> roles) {
        String primaryRole = roles.iterator().next().name();
        return userRepository.findByPhoneE164(phoneE164)
            .map(existing -> {
                existing.setLastLoginAt(OffsetDateTime.now(clock));
                return userRepository.save(existing);
            })
            .orElseGet(() -> {
                User newUser = new User(phoneE164, primaryRole, "ACTIVE");
                newUser.setLastLoginAt(OffsetDateTime.now(clock));
                return userRepository.save(newUser);
            });
    }

    private void ensureEnabled() {
        if (!enabled) {
            throw new ResourceNotFoundException("Mock auth endpoint is disabled");
        }
    }

    private Set<ActorRole> normalizeRoles(Set<ActorRole> roles) {
        if (roles == null || roles.isEmpty()) {
            return Set.of(ActorRole.CUSTOMER);
        }
        return EnumSet.copyOf(roles);
    }

    private record PendingLogin(
        String phoneE164,
        Set<ActorRole> roles,
        OffsetDateTime expiresAt
    ) {
    }
}
