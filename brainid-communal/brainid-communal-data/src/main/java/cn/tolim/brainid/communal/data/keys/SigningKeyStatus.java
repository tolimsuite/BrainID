package cn.tolim.brainid.communal.data.keys;

import java.util.Locale;

public enum SigningKeyStatus {
    ACTIVE,
    RETIRED,
    REVOKED;

    public String value() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static SigningKeyStatus fromValue(String value) {
        return valueOf(value.trim().toUpperCase(Locale.ROOT));
    }
}