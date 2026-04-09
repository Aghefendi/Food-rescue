package com.foodrescue.app.shared.security;

public enum ActorRole {
    ADMIN,
    MERCHANT,
    CUSTOMER,
    SYSTEM;

    public static ActorRole fromClaim(String value) {
        return ActorRole.valueOf(value.trim().toUpperCase());
    }
}
