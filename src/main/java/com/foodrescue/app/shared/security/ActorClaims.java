package com.foodrescue.app.shared.security;

import com.foodrescue.app.shared.exception.UnauthorizedException;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;

public final class ActorClaims {

    private ActorClaims() {
    }

    public static Set<ActorRole> resolveRoles(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof Jwt jwt)) {
            return Set.of();
        }

        Set<ActorRole> roles = new LinkedHashSet<>();
        collectRoles(roles, jwt.getClaims().get("roles"));
        collectRoles(roles, jwt.getClaims().get("role"));
        return roles;
    }

    public static Long resolveActorUserId(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof Jwt jwt)) {
            return null;
        }

        Long userId = parseLong(jwt.getClaims().get("user_id"));
        if (userId != null) {
            return userId;
        }

        return parseLong(jwt.getSubject());
    }

    public static Long resolveValidatedActorUserId(
        Authentication authentication,
        Long requestedUserId,
        String fieldName
    ) {
        if (authentication == null) {
            throw new UnauthorizedException("Authentication required");
        }

        Long actorUserId = resolveActorUserId(authentication);
        if (actorUserId == null) {
            throw new UnauthorizedException("Missing actor user_id claim");
        }

        if (requestedUserId != null && !actorUserId.equals(requestedUserId)) {
            // ADMIN can query on behalf of any user
            Set<ActorRole> roles = resolveRoles(authentication);
            if (!roles.contains(ActorRole.ADMIN)) {
                throw new UnauthorizedException(fieldName + " does not match authenticated actor");
            }
            return requestedUserId;
        }

        return actorUserId;
    }

    private static void collectRoles(Set<ActorRole> target, Object claim) {
        if (claim == null) {
            return;
        }

        if (claim instanceof String roleText) {
            addRole(target, roleText);
            return;
        }

        if (claim instanceof Collection<?> collection) {
            for (Object item : collection) {
                addRole(target, item == null ? null : item.toString());
            }
        }
    }

    private static void addRole(Set<ActorRole> target, String roleValue) {
        if (roleValue == null || roleValue.isBlank()) {
            return;
        }

        String normalized = roleValue.trim().toUpperCase();
        if (normalized.startsWith("ROLE_")) {
            normalized = normalized.substring("ROLE_".length());
        }

        try {
            target.add(ActorRole.fromClaim(normalized));
        } catch (IllegalArgumentException ignored) {
            // Ignore unknown roles to support forward-compatible claim payloads.
        }
    }

    private static Long parseLong(Object value) {
        if (value == null) {
            return null;
        }

        if (value instanceof Number number) {
            return number.longValue();
        }

        try {
            return Long.parseLong(value.toString().trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}
