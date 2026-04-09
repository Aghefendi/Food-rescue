package com.foodrescue.app.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.foodrescue.app.auth.domain.User;
import com.foodrescue.app.auth.dto.AuthLoginRequest;
import com.foodrescue.app.auth.dto.AuthLoginResponse;
import com.foodrescue.app.auth.dto.AuthVerifyRequest;
import com.foodrescue.app.auth.dto.AuthVerifyResponse;
import com.foodrescue.app.auth.repository.UserRepository;
import com.foodrescue.app.shared.exception.ResourceNotFoundException;
import com.foodrescue.app.shared.exception.UnauthorizedException;
import com.foodrescue.app.shared.security.ActorRole;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

class MockAuthServiceTest {

    private static final String JWT_SECRET = "test-jwt-secret-test-jwt-secret-test-jwt-secret";

    private MockAuthService mockAuthService;
    private JwtDecoder jwtDecoder;
    private UserRepository userRepository;

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(Instant.now(), ZoneOffset.UTC);
        userRepository = mock(UserRepository.class);

        when(userRepository.findByPhoneE164(anyString())).thenReturn(Optional.empty());
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            if (user.getId() == null) {
                Field idField = User.class.getDeclaredField("id");
                idField.setAccessible(true);
                idField.set(user, 77L);
            }
            return user;
        });

        JwtTokenGenerator tokenGenerator = new JwtTokenGenerator(JWT_SECRET, fixedClock);

        mockAuthService = new MockAuthService(
            true,
            "000000",
            fixedClock,
            new ConcurrentHashMap<>(),
            userRepository,
            tokenGenerator
        );

        SecretKey secretKey = new SecretKeySpec(JWT_SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        jwtDecoder = NimbusJwtDecoder.withSecretKey(secretKey)
            .macAlgorithm(MacAlgorithm.HS256)
            .build();
    }

    @Test
    void shouldIssueSignedJwtForSuccessfulVerification() {
        AuthLoginResponse loginResponse = mockAuthService.login(new AuthLoginRequest(
            "+100551112233",
            77L,
            Set.of(ActorRole.MERCHANT)
        ));

        AuthVerifyResponse verifyResponse = mockAuthService.verify(new AuthVerifyRequest(
            loginResponse.loginId(),
            "000000"
        ));

        Jwt jwt = jwtDecoder.decode(verifyResponse.accessToken());

        assertThat(verifyResponse.tokenType()).isEqualTo("Bearer");
        assertThat(verifyResponse.expiresInSeconds()).isEqualTo(3_600L);
        assertThat(verifyResponse.userId()).isEqualTo(77L);
        assertThat(verifyResponse.roles()).containsExactly(ActorRole.MERCHANT);
        assertThat(jwt.getSubject()).isEqualTo("77");
        assertThat(((Number) jwt.getClaim("user_id")).longValue()).isEqualTo(77L);
        assertThat(jwt.getClaimAsStringList("roles")).containsExactly("MERCHANT");
    }

    @Test
    void shouldRejectVerificationWhenOtpIsInvalid() {
        AuthLoginResponse loginResponse = mockAuthService.login(new AuthLoginRequest(
            "+100301234567",
            null,
            Set.of(ActorRole.CUSTOMER)
        ));

        assertThatThrownBy(() -> mockAuthService.verify(new AuthVerifyRequest(loginResponse.loginId(), "111111")))
            .isInstanceOf(UnauthorizedException.class)
            .hasMessageContaining("Invalid verification code");
    }

    @Test
    void shouldDefaultToCustomerRoleWhenRolesMissing() {
        AuthLoginResponse loginResponse = mockAuthService.login(new AuthLoginRequest(
            "+100321234567",
            501L,
            null
        ));

        AuthVerifyResponse verifyResponse = mockAuthService.verify(new AuthVerifyRequest(
            loginResponse.loginId(),
            "000000"
        ));

        assertThat(verifyResponse.roles()).containsExactly(ActorRole.CUSTOMER);
    }

    @Test
    void shouldUsePersistedRoleForExistingUser() throws Exception {
        User existingUser = new User("+100551110000", "CUSTOMER", "ACTIVE");
        setUserId(existingUser, 88L);

        when(userRepository.findByPhoneE164("+100551110000")).thenReturn(Optional.of(existingUser));

        AuthLoginResponse loginResponse = mockAuthService.login(new AuthLoginRequest(
            "+100551110000",
            88L,
            Set.of(ActorRole.MERCHANT)
        ));

        AuthVerifyResponse verifyResponse = mockAuthService.verify(new AuthVerifyRequest(
            loginResponse.loginId(),
            "000000"
        ));

        Jwt jwt = jwtDecoder.decode(verifyResponse.accessToken());

        assertThat(existingUser.getRole()).isEqualTo("CUSTOMER");
        assertThat(verifyResponse.roles()).containsExactly(ActorRole.CUSTOMER);
        assertThat(jwt.getClaimAsStringList("roles")).containsExactly("CUSTOMER");
    }

    @Test
    void shouldRejectWhenMockAuthDisabled() {
        JwtTokenGenerator tokenGen = new JwtTokenGenerator(JWT_SECRET, Clock.systemUTC());
        MockAuthService disabledService = new MockAuthService(
            false,
            "000000",
            Clock.systemUTC(),
            Map.of(),
            userRepository,
            tokenGen
        );

        assertThatThrownBy(() -> disabledService.login(new AuthLoginRequest(
            "+100321234567",
            501L,
            Set.of(ActorRole.CUSTOMER)
        )))
            .isInstanceOf(ResourceNotFoundException.class)
            .hasMessageContaining("disabled");
    }

    private static void setUserId(User user, Long id) throws Exception {
        Field idField = User.class.getDeclaredField("id");
        idField.setAccessible(true);
        idField.set(user, id);
    }
}
