package cn.tolim.brainid.core.security.role;

import java.time.Instant;
import java.util.Objects;

public record Role(
        long id,
        String code,
        String name,
        RoleStatus status,
        int version,
        Instant createdAt,
        Instant updatedAt) {

    public Role {
        requireText(code, "code");
        requireText(name, "name");
        Objects.requireNonNull(status, "status must not be null");
        Objects.requireNonNull(createdAt, "createdAt must not be null");
        Objects.requireNonNull(updatedAt, "updatedAt must not be null");
    }

    private static void requireText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }
}