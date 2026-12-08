package cn.tolim.brainid.core.identity.external;

import java.util.Locale;
import java.util.Objects;

public record ExternalIdentityProfile(
        ExternalIdentity identity,
        String displayName,
        String email,
        String phone) {

    public ExternalIdentityProfile {
        Objects.requireNonNull(identity, "identity must not be null");
        displayName = normalize(displayName);
        email = normalizeEmail(email);
        phone = normalize(phone);
    }

    private static String normalize(String value) {
        if (value == null) {
            return null;
        }
        String normalized = value.strip();
        return normalized.isEmpty() ? null : normalized;
    }

    private static String normalizeEmail(String value) {
        String normalized = normalize(value);
        return normalized == null ? null : normalized.toLowerCase(Locale.ROOT);
    }
}