package cn.tolim.brainid.core.identity.domain;

import java.util.Locale;
import java.util.regex.Pattern;

public record LoginName(String value) {

    private static final Pattern PATTERN = Pattern.compile("[a-z0-9][a-z0-9._@-]{2,63}");

    public LoginName {
        if (value == null || !PATTERN.matcher(value).matches()) {
            throw new IllegalArgumentException(
                    "loginName must match " + PATTERN.pattern() + " but was " + value);
        }
    }

    public static LoginName of(String raw) {
        if (raw == null) {
            throw new IllegalArgumentException("loginName must not be null");
        }
        return new LoginName(raw.strip().toLowerCase(Locale.ROOT));
    }
}