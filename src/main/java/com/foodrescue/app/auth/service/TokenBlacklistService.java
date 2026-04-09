package com.foodrescue.app.auth.service;

import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

@Service
public class TokenBlacklistService {

    private static final Logger log = LoggerFactory.getLogger(TokenBlacklistService.class);
    private static final String PREFIX = "token-blacklist:";

    private final StringRedisTemplate redisTemplate;

    public TokenBlacklistService(ObjectProvider<StringRedisTemplate> redisTemplateProvider) {
        this.redisTemplate = redisTemplateProvider.getIfAvailable();
    }

    public void blacklist(String jti, Duration ttl) {
        if (redisTemplate == null || jti == null) {
            log.warn("Cannot blacklist token: Redis unavailable or JTI null");
            return;
        }
        if (ttl.isNegative() || ttl.isZero()) {
            return;
        }
        redisTemplate.opsForValue().set(PREFIX + jti, "1", ttl);
        log.info("AUTH_TOKEN_BLACKLISTED: jti={}", jti);
    }

    public boolean isBlacklisted(String jti) {
        if (redisTemplate == null || jti == null) {
            return false;
        }
        try {
            return Boolean.TRUE.equals(redisTemplate.hasKey(PREFIX + jti));
        } catch (Exception ex) {
            log.warn("Redis blacklist check failed, allowing token: {}", ex.getMessage());
            return false;
        }
    }
}
