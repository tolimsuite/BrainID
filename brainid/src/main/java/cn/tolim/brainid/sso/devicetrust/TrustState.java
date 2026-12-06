package cn.tolim.brainid.sso.devicetrust;

import java.util.Locale;

public enum TrustState {

    UNTRUSTED,
    TRUSTED,
    REVOKED;

    public String value() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static TrustState from(String value) {
        return valueOf(value.toUpperCase(Locale.ROOT));
    }
}