package com.foodrescue.app.shared.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class RoleGuardFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(RoleGuardFilter.class);

    private static final Set<String> CUSTOMER_ONLY_PATHS = Set.of(
        "/v1/orders/reserve",
        "/v1/orders/active",
        "/v1/orders/history",
        "/v1/payments/iyzico/init",
        "/v1/notification-preferences"
    );

    private static final String PREFIX_FAVORITES = "/v1/favorites/";
    private static final String PREFIX_DEVICES = "/v1/devices";
    private static final String PREFIX_CONSENTS = "/v1/consents";
    private static final String PREFIX_ORDERS = "/v1/orders/";
    private static final String PREFIX_MERCHANT = "/v1/merchant/";
    private static final String PREFIX_ADMIN = "/v1/admin/";

    private final ObjectMapper objectMapper;

    public RoleGuardFilter(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();

        if (path.startsWith("/auth/")) {
            return true;
        }
        if (path.startsWith("/actuator/")) {
            return true;
        }
        if (path.equals("/v1/bags/nearby") || path.matches("/v1/stores/[^/]+")) {
            return true;
        }
        if (path.equals("/v1/payments/iyzico/callback")) {
            return true;
        }

        return false;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
        throws ServletException, IOException {

        String path = request.getRequestURI();
        ActorRole requiredRole = determineRequiredRole(path);

        if (requiredRole == null) {
            filterChain.doFilter(request, response);
            return;
        }

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        Set<ActorRole> actorRoles = ActorClaims.resolveRoles(authentication);
        if (actorRoles.isEmpty()) {
            writeForbidden(response, request, "Missing actor role claim");
            return;
        }

        if (!isAuthorized(requiredRole, actorRoles, path)) {
            log.warn("ACCESS_DENIED: path={}, requiredRole={}, actorRoles={}, remoteAddr={}",
                path, requiredRole, actorRoles, request.getRemoteAddr());
            writeForbidden(response, request, "Actor role is not authorized for this endpoint");
            return;
        }

        filterChain.doFilter(request, response);
    }

    private ActorRole determineRequiredRole(String path) {
        if (path.startsWith(PREFIX_ADMIN)) {
            return ActorRole.ADMIN;
        }
        if (path.equals("/v1/merchant/stores/onboard")) {
            return null; // any authenticated user can apply for merchant onboarding
        }
        if (path.startsWith(PREFIX_MERCHANT)) {
            return ActorRole.MERCHANT;
        }
        if (path.startsWith(PREFIX_ORDERS) && path.endsWith("/cancel")) {
            return ActorRole.CUSTOMER;
        }
        if (path.startsWith(PREFIX_FAVORITES)
            || path.startsWith(PREFIX_DEVICES)
            || path.startsWith(PREFIX_CONSENTS)
            || CUSTOMER_ONLY_PATHS.contains(path)) {
            return ActorRole.CUSTOMER;
        }

        return null;
    }

    private boolean isAuthorized(ActorRole requiredRole, Set<ActorRole> actorRoles, String path) {
        if (requiredRole == ActorRole.ADMIN) {
            return actorRoles.contains(ActorRole.ADMIN);
        }

        if (requiredRole == ActorRole.MERCHANT) {
            return actorRoles.contains(ActorRole.MERCHANT) || actorRoles.contains(ActorRole.ADMIN);
        }

        if (requiredRole == ActorRole.CUSTOMER) {
            if (path.startsWith(PREFIX_CONSENTS) || path.equals("/v1/orders/history")) {
                return actorRoles.contains(ActorRole.CUSTOMER) || actorRoles.contains(ActorRole.ADMIN);
            }
            return actorRoles.contains(ActorRole.CUSTOMER);
        }

        return false;
    }

    private void writeForbidden(HttpServletResponse response, HttpServletRequest request, String message) throws IOException {
        HttpStatus status = HttpStatus.FORBIDDEN;
        ProblemDetail body = ProblemDetail.forStatusAndDetail(status, message);
        body.setTitle(status.getReasonPhrase());
        body.setInstance(URI.create(request.getRequestURI()));
        body.setProperty("timestamp", OffsetDateTime.now(ZoneOffset.UTC));
        body.setProperty("error", status.getReasonPhrase());
        body.setProperty("message", message);
        body.setProperty("path", request.getRequestURI());
        body.setProperty("details", List.of());

        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getWriter(), body);
    }
}
