package cn.tolim.brainid.communal.core.http;

import java.util.Optional;

public final class BearerTokens {

    private static final String SCHEME_PREFIX = "Bearer ";

    public static String header(String token) {
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("token must not be blank");
        }
        String trimmed = token.strip();
        if (containsControlCharacter(trimmed)) {
            throw new IllegalArgumentException("token must not contain control characters");
        }
        return SCHEME_PREFIX + trimmed;
    }

    public static Optional<String> fromHeader(String header) {
        if (header == null) {
            return Optional.empty();
        }
        String trimmed = header.strip();
        if (trimmed.length() <= SCHEME_PREFIX.length()
                || !trimmed.regionMatches(true, 0, SCHEME_PREFIX, 0, SCHEME_PREFIX.length())) {
            return Optional.empty();
        }
        String token = trimmed.substring(SCHEME_PREFIX.length()).strip();
        if (token.isEmpty() || containsControlCharacter(token)) {
            return Optional.empty();
        }
        return Optional.of(token);
    }

    // control characters would inject extra lines into the header value when the token is written out
    private static boolean containsControlCharacter(String value) {
        return value.chars().anyMatch(character -> character < 0x20 || character == 0x7F);
    }

    private BearerTokens() {
    }
}