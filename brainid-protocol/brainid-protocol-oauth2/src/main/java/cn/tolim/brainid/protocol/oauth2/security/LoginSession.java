package cn.tolim.brainid.protocol.oauth2.security;

import java.time.Instant;

public record LoginSession(String loginId, Instant authenticatedAt) {

    public LoginSession {
        if (loginId == null || loginId.isBlank()) {
            throw new IllegalArgumentException("loginId must not be blank");
        }
        if (authenticatedAt == null) {
            throw new IllegalArgumentException("authenticatedAt must not be null");
        }
    }
}