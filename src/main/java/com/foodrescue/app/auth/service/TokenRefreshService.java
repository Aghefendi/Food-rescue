package com.foodrescue.app.auth.service;

import com.foodrescue.app.auth.domain.User;
import com.foodrescue.app.auth.dto.AuthVerifyResponse;
import com.foodrescue.app.auth.repository.UserRepository;
import com.foodrescue.app.shared.exception.ResourceNotFoundException;
import com.foodrescue.app.shared.security.ActorRole;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TokenRefreshService {

    private final UserRepository userRepository;
    private final JwtTokenGenerator tokenGenerator;

    public TokenRefreshService(
        UserRepository userRepository,
        JwtTokenGenerator tokenGenerator
    ) {
        this.userRepository = userRepository;
        this.tokenGenerator = tokenGenerator;
    }

    @Transactional(readOnly = true)
    public AuthVerifyResponse refresh(Long userId) {
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));

        Set<ActorRole> roles = Set.of(ActorRole.fromClaim(user.getRole()));
        String accessToken = tokenGenerator.generate(user.getId(), roles);

        return new AuthVerifyResponse(
            accessToken,
            "Bearer",
            tokenGenerator.getAccessTokenTtl().toSeconds(),
            user.getId(),
            roles
        );
    }
}
