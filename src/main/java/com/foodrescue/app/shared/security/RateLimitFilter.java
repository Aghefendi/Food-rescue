package com.foodrescue.app.shared.security;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(RateLimitFilter.class);
    private static final int TOO_MANY_REQUESTS = 429;
    private static final String PREFIX_ADMIN = "/v1/admin/";
    private static final String PREFIX_MERCHANT_REDEEM = "/v1/merchant/orders/";
    private static final long REDIS_RETRY_DELAY_MS = 30000L;

    private static final int AUTH_MAX_REQUESTS = 10;
    private static final long AUTH_WINDOW_MS = 60_000L;

    private static final int CALLBACK_MAX_REQUESTS = 20;
    private static final long CALLBACK_WINDOW_MS = 60_000L;

    private final ObjectMapper objectMapper;
    private final boolean enabled;
    private final int maxRequests;
    private final long windowMs;
    private final RateLimitStore store;
    private final StringRedisTemplate redisTemplate;
    private final Cache<String, Deque<Long>> requestHistory;

    private volatile long redisRetryAfterMs;

    public RateLimitFilter(
        ObjectMapper objectMapper,
        @Value("${security.rate-limit.enabled:true}") boolean enabled,
        @Value("${security.rate-limit.store:caffeine}") String store,
        @Value("${security.rate-limit.max-requests:60}") int maxRequests,
        @Value("${security.rate-limit.window-ms:60000}") long windowMs,
        @Value("${security.rate-limit.max-keys:10000}") long maxKeys,
        ObjectProvider<StringRedisTemplate> redisTemplateProvider
    ) {
        this.objectMapper = objectMapper;
        this.enabled = enabled;
        this.store = RateLimitStore.fromProperty(store);
        this.maxRequests = maxRequests;
        this.windowMs = Math.max(windowMs, 1000L);
        this.redisTemplate = redisTemplateProvider.getIfAvailable();
        long effectiveWindowMs = Math.max(windowMs, 1000L);
        this.requestHistory = Caffeine.newBuilder()
            .maximumSize(Math.max(maxKeys, 100L))
            .expireAfterAccess(Duration.ofMillis(effectiveWindowMs * 2))
            .build();
    }

    private static String normalizePath(String path) {
        if (path == null || path.isEmpty()) {
            return "/";
        }
        // Strip trailing slashes (but keep root "/")
        while (path.length() > 1 && path.endsWith("/")) {
            path = path.substring(0, path.length() - 1);
        }
        return path;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if (!enabled) {
            return true;
        }

        String path = normalizePath(request.getRequestURI());
        String method = request.getMethod();

        if ("OPTIONS".equalsIgnoreCase(method)) {
            return true;
        }

        if (path.equals("/v1/orders/reserve")
            || path.equals("/v1/payments/iyzico/init")
            || path.equals("/v1/payments/iyzico/callback")
            || path.startsWith("/auth/")) {
            return false;
        }

        if (path.startsWith(PREFIX_ADMIN)) {
            return false;
        }

        return !(path.startsWith(PREFIX_MERCHANT_REDEEM) && path.endsWith("/redeem"));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
        throws ServletException, IOException {

        String path = normalizePath(request.getRequestURI());
        String clientKey = resolveClientKey(request);
        String key = clientKey + "|" + path;
        long now = System.currentTimeMillis();

        int effectiveMax;
        long effectiveWindow;
        if (isAuthPath(path)) {
            effectiveMax = AUTH_MAX_REQUESTS;
            effectiveWindow = AUTH_WINDOW_MS;
        } else if (isCallbackPath(path)) {
            effectiveMax = CALLBACK_MAX_REQUESTS;
            effectiveWindow = CALLBACK_WINDOW_MS;
        } else {
            effectiveMax = maxRequests;
            effectiveWindow = windowMs;
        }

        boolean limited = store == RateLimitStore.REDIS
            ? isRateLimitedByRedisOrFallback(key, now, effectiveMax, effectiveWindow)
            : isRateLimitedByCaffeine(key, now, effectiveMax, effectiveWindow);

        if (limited) {
            writeTooManyRequests(response, request);
            return;
        }

        filterChain.doFilter(request, response);
    }

    private static boolean isAuthPath(String path) {
        return path.startsWith("/auth/");
    }

    private static boolean isCallbackPath(String path) {
        return path.equals("/v1/payments/iyzico/callback");
    }

    private boolean isRateLimitedByRedisOrFallback(String key, long now, int limit, long window) {
        if (redisTemplate == null) {
            return isRateLimitedByCaffeine(key, now, limit, window);
        }

        if (redisRetryAfterMs > now) {
            return isRateLimitedByCaffeine(key, now, limit, window);
        }

        try {
            Long count = redisTemplate.opsForValue().increment(redisKey(key));
            if (count == null) {
                return isRateLimitedByCaffeine(key, now, limit, window);
            }

            if (count == 1L) {
                redisTemplate.expire(redisKey(key), Duration.ofMillis(window));
            }

            return count > limit;
        } catch (Exception ex) {
            log.warn("Redis rate-limit check failed, falling back to Caffeine for {}ms: {}", REDIS_RETRY_DELAY_MS, ex.getMessage());
            redisRetryAfterMs = now + REDIS_RETRY_DELAY_MS;
            return isRateLimitedByCaffeine(key, now, limit, window);
        }
    }

    private boolean isRateLimitedByCaffeine(String key, long now, int limit, long window) {
        Deque<Long> timestamps = requestHistory.get(key, ignored -> new ArrayDeque<>());

        synchronized (timestamps) {
            while (!timestamps.isEmpty() && now - timestamps.peekFirst() > window) {
                timestamps.pollFirst();
            }

            if (timestamps.size() >= limit) {
                return true;
            }

            timestamps.addLast(now);
        }

        return false;
    }

    private String redisKey(String key) {
        return "rate-limit:" + key;
    }

    private String resolveClientKey(HttpServletRequest request) {
        String remoteAddr = request.getRemoteAddr() == null ? "unknown" : request.getRemoteAddr();
        String forwardedFor = request.getHeader("X-Forwarded-For");
        if (forwardedFor != null && !forwardedFor.isBlank()) {
            // Use remoteAddr (trusted proxy IP) as primary key to prevent
            // X-Forwarded-For spoofing. The forwarded client IP is appended
            // only for differentiation behind a shared proxy.
            String clientIp = forwardedFor.split(",")[0].trim();
            return remoteAddr + "_" + clientIp;
        }
        return remoteAddr;
    }

    private void writeTooManyRequests(HttpServletResponse response, HttpServletRequest request) throws IOException {
        HttpStatus status = HttpStatus.TOO_MANY_REQUESTS;
        ProblemDetail body = ProblemDetail.forStatusAndDetail(status, "Rate limit exceeded");
        body.setTitle(status.getReasonPhrase());
        body.setInstance(URI.create(request.getRequestURI()));
        body.setProperty("timestamp", OffsetDateTime.now(ZoneOffset.UTC));
        body.setProperty("error", status.getReasonPhrase());
        body.setProperty("message", "Rate limit exceeded");
        body.setProperty("path", request.getRequestURI());
        body.setProperty("details", List.of());

        response.setStatus(TOO_MANY_REQUESTS);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getWriter(), body);
    }

    private enum RateLimitStore {
        REDIS,
        CAFFEINE;

        static RateLimitStore fromProperty(String value) {
            if (value == null) {
                return CAFFEINE;
            }

            return switch (value.trim().toLowerCase()) {
                case "redis" -> REDIS;
                default -> CAFFEINE;
            };
        }
    }
}
