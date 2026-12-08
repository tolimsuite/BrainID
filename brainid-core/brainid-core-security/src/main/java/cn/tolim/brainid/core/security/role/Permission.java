package cn.tolim.brainid.core.security.role;

import java.time.Instant;
import java.util.Objects;

public record Permission(
        long id,
        String code,
        String name,
        String resource,
        String action,
        int version,
        Instant createdAt,
        Instant updatedAt) {

    public Permission {
        requireText(code, "code");
        requireText(name, "name");
        requireText(resource, "resource");
        requireText(action, "action");
        Objects.requireNonNull(createdAt, "createdAt must not be null");
        Objects.requireNonNull(updatedAt, "updatedAt must not be null");
    }

    private static void requireText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }
}