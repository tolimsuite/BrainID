package cn.tolim.brainid.communal.cache.key;

import java.util.regex.Pattern;

public record CacheKey(String value) {

    public static final int MAX_KEY_LENGTH = 256;

    private static final String PREFIX = "brainid:";
    private static final int MAX_IDENTIFIER_LENGTH = 32;
    private static final int MAX_SEGMENT_LENGTH = 64;
    private static final Pattern IDENTIFIER = Pattern.compile("[a-z][a-z0-9_]*");
    private static final Pattern SEGMENT = Pattern.compile("[a-z0-9][a-z0-9_.-]*");
    private static final Pattern VERSION_TOKEN = Pattern.compile("v[0-9]+");
    private static final Pattern CANONICAL_VERSION = Pattern.compile("v[1-9][0-9]*");

    public CacheKey {
        validate(value);
    }

    public static CacheKey of(String service, String entity, String... segments) {
        return new CacheKey(render(0, service, entity, segments));
    }

    public static CacheKey versioned(int schemaVersion, String service, String entity, String... segments) {
        if (schemaVersion < 1) {
            throw new IllegalArgumentException("schemaVersion must be at least 1 but was " + schemaVersion);
        }
        return new CacheKey(render(schemaVersion, service, entity, segments));
    }

    private static String render(int schemaVersion, String service, String entity, String... segments) {
        requireIdentifier("service", service);
        requireIdentifier("entity", entity);
        StringBuilder rendered = new StringBuilder(PREFIX).append(service).append(':').append(entity);
        if (schemaVersion > 0) {
            rendered.append(":v").append(schemaVersion);
        }
        for (String segment : segments) {
            requireSegment(segment);
            rendered.append(':').append(segment);
        }
        return rendered.toString();
    }

    private static void validate(String value) {
        if (value == null) {
            throw new IllegalArgumentException("cache key must not be null");
        }
        if (value.length() > MAX_KEY_LENGTH) {
            throw new IllegalArgumentException(
                    "cache key '" + value + "' exceeds " + MAX_KEY_LENGTH + " characters");
        }
        if (!value.startsWith(PREFIX)) {
            throw new IllegalArgumentException("cache key '" + value + "' must start with " + PREFIX);
        }
        String[] parts = value.split(":", -1);
        if (parts.length < 3) {
            throw new IllegalArgumentException(
                    "cache key '" + value + "' must contain a service and an entity");
        }
        requireIdentifier("service", parts[1]);
        requireIdentifier("entity", parts[2]);
        int next = 3;
        if (next < parts.length && VERSION_TOKEN.matcher(parts[next]).matches()) {
            requireCanonicalVersion(parts[next]);
            next++;
        }
        for (; next < parts.length; next++) {
            requireSegment(parts[next]);
        }
    }

    private static void requireCanonicalVersion(String token) {
        if (!CANONICAL_VERSION.matcher(token).matches()) {
            throw new IllegalArgumentException("version segment '" + token
                    + "' must be v followed by a positive schema version without leading zeros");
        }
    }

    private static void requireIdentifier(String role, String part) {
        if (part == null) {
            throw new IllegalArgumentException(role + " must not be null");
        }
        if (part.isEmpty()) {
            throw new IllegalArgumentException(role + " must not be empty");
        }
        if (part.length() > MAX_IDENTIFIER_LENGTH) {
            throw new IllegalArgumentException(
                    role + " '" + part + "' exceeds " + MAX_IDENTIFIER_LENGTH + " characters");
        }
        if (!IDENTIFIER.matcher(part).matches()) {
            throw new IllegalArgumentException(role + " '" + part + "' must match " + IDENTIFIER.pattern());
        }
    }

    private static void requireSegment(String segment) {
        if (segment == null) {
            throw new IllegalArgumentException("segment must not be null");
        }
        if (segment.isEmpty()) {
            throw new IllegalArgumentException("segment must not be empty");
        }
        if (segment.length() > MAX_SEGMENT_LENGTH) {
            throw new IllegalArgumentException(
                    "segment '" + segment + "' exceeds " + MAX_SEGMENT_LENGTH + " characters");
        }
        if (!SEGMENT.matcher(segment).matches()) {
            throw new IllegalArgumentException("segment '" + segment + "' must match " + SEGMENT.pattern());
        }
    }
}