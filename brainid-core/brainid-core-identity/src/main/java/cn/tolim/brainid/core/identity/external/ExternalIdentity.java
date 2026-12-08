package cn.tolim.brainid.core.identity.external;

import java.util.regex.Pattern;

public record ExternalIdentity(String provider, String externalId) {

    private static final Pattern PROVIDER_PATTERN = Pattern.compile("[a-z][a-z0-9_]*");
    private static final int MAX_EXTERNAL_ID_LENGTH = 255;

    public ExternalIdentity {
        if (provider == null || !PROVIDER_PATTERN.matcher(provider).matches()) {
            throw new IllegalArgumentException(
                    "provider must match " + PROVIDER_PATTERN.pattern() + " but was " + provider);
        }
        if (externalId == null || externalId.isBlank() || externalId.length() > MAX_EXTERNAL_ID_LENGTH) {
            throw new IllegalArgumentException(
                    "externalId must not be blank and at most " + MAX_EXTERNAL_ID_LENGTH + " characters");
        }
    }
}