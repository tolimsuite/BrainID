package cn.tolim.brainid.core.tenant.domain;

import java.util.Locale;
import java.util.regex.Pattern;

public record TenantCode(String value) {

    private static final Pattern PATTERN = Pattern.compile("[a-z][a-z0-9_-]{1,63}");

    public TenantCode {
        if (value == null || !PATTERN.matcher(value).matches()) {
            throw new IllegalArgumentException(
                    "tenant code must match " + PATTERN.pattern() + " but was " + value);
        }
    }

    public static TenantCode of(String raw) {
        if (raw == null) {
            throw new IllegalArgumentException("tenant code must not be null");
        }
        String normalized = raw.strip().toLowerCase(Locale.ROOT);
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException("tenant code must not be blank: \"" + raw + "\"");
        }
        return new TenantCode(normalized);
    }
}