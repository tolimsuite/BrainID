package cn.tolim.brainid.communal.data.keys;

import cn.tolim.brainid.communal.core.error.ValidationException;

import java.util.Locale;

public enum SigningKeyPurpose {
    OAUTH("oauth"),
    SAML("saml");

    private final String value;

    SigningKeyPurpose(String value) {
        this.value = value;
    }

    public String value() {
        return value;
    }

    public static SigningKeyPurpose fromValue(String value) {
        if (value != null) {
            String normalized = value.trim().toLowerCase(Locale.ROOT);
            for (SigningKeyPurpose purpose : values()) {
                if (purpose.value.equals(normalized)) {
                    return purpose;
                }
            }
        }
        throw new ValidationException("SIGNING_KEY_PURPOSE_INVALID",
                "Signing key purpose must be oauth or saml but was " + value);
    }
}