package com.foodrescue.app.auth.service;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseToken;
import com.foodrescue.app.auth.domain.User;
import com.foodrescue.app.auth.dto.AuthVerifyResponse;
import com.foodrescue.app.auth.dto.FirebaseAuthRequest;
import com.foodrescue.app.auth.repository.UserRepository;
import com.foodrescue.app.shared.exception.UnauthorizedException;
import com.foodrescue.app.shared.security.ActorRole;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@ConditionalOnProperty(name = "firebase.project-id")
public class FirebaseAuthService {

    private static final Logger log = LoggerFactory.getLogger(FirebaseAuthService.class);

    private final FirebaseAuth firebaseAuth;
    private final UserRepository userRepository;
    private final JwtTokenGenerator tokenGenerator;
    private final Clock clock;

    public FirebaseAuthService(
        FirebaseAuth firebaseAuth,
        UserRepository userRepository,
        JwtTokenGenerator tokenGenerator
    ) {
        this.firebaseAuth = firebaseAuth;
        this.userRepository = userRepository;
        this.tokenGenerator = tokenGenerator;
        this.clock = Clock.systemUTC();
    }

    @Transactional
    public AuthVerifyResponse authenticate(FirebaseAuthRequest request) {
        FirebaseToken firebaseToken;
        try {
            firebaseToken = firebaseAuth.verifyIdToken(request.idToken());
        } catch (FirebaseAuthException ex) {
            log.warn("AUTH_FIREBASE_FAILED: token verification error={}", ex.getMessage());
            throw new UnauthorizedException("Invalid or expired Firebase token");
        }

        String phoneNumber = firebaseToken.getClaims().get("phone_number") != null
            ? firebaseToken.getClaims().get("phone_number").toString()
            : null;

        if (phoneNumber == null || phoneNumber.isBlank()) {
            log.warn("AUTH_FIREBASE_FAILED: token missing phone_number claim, uid={}", firebaseToken.getUid());
            throw new UnauthorizedException("Firebase token does not contain a phone number");
        }

        String normalizedPhone = PhoneUtils.normalize(phoneNumber);
        if (!normalizedPhone.matches("^\\+?[1-9][0-9]{7,14}$")) {
            log.warn("AUTH_FIREBASE_FAILED: invalid phone format, uid={}", firebaseToken.getUid());
            throw new UnauthorizedException("Invalid phone number format in Firebase token");
        }
        String firebaseUid = firebaseToken.getUid();
        User user = findOrCreateUser(normalizedPhone, firebaseUid);

        user.setLastLoginAt(OffsetDateTime.now(clock));
        userRepository.save(user);

        Set<ActorRole> roles = Set.of(ActorRole.fromClaim(user.getRole()));
        String accessToken = tokenGenerator.generate(user.getId(), roles);

        log.info("AUTH_LOGIN_SUCCESS: userId={}, phone={}, provider=firebase", user.getId(), PhoneUtils.mask(normalizedPhone));

        return new AuthVerifyResponse(
            accessToken,
            "Bearer",
            tokenGenerator.getAccessTokenTtl().toSeconds(),
            user.getId(),
            roles
        );
    }

    private User findOrCreateUser(String phoneE164, String firebaseUid) {
        return userRepository.findByPhoneE164(phoneE164)
            .map(existing -> {
                if (existing.getFirebaseUid() == null && firebaseUid != null) {
                    log.info("Linking Firebase UID to existing user: userId={}", existing.getId());
                    existing.setFirebaseUid(firebaseUid);
                }
                return existing;
            })
            .orElseGet(() -> {
                log.info("Creating new user for phone: {}", PhoneUtils.mask(phoneE164));
                User newUser = new User(phoneE164, ActorRole.CUSTOMER.name(), "ACTIVE");
                newUser.setFirebaseUid(firebaseUid);
                return userRepository.save(newUser);
            });
    }
}
