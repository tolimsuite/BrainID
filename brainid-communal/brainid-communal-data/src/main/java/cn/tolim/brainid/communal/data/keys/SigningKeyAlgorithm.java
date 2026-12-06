package cn.tolim.brainid.communal.data.keys;

import cn.tolim.brainid.communal.core.error.ValidationException;

import java.util.Locale;

public enum SigningKeyAlgorithm {
    RS256,
    RS384,
    RS512,
    ES256;

    public static SigningKeyAlgorithm fromValue(String value) {
        if (value != null) {
            String normalized = value.trim().toUpperCase(Locale.ROOT);
            for (SigningKeyAlgorithm algorithm : values()) {
                if (algorithm.name().equals(normalized)) {
                    return algorithm;
                }
            }
        }
        throw new ValidationException("SIGNING_KEY_ALGORITHM_INVALID",
                "Signing key algorithm must be RS256, RS384, RS512 or ES256 but was " + value);
    }
}