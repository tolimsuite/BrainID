package cn.tolim.brainid.oapi.sdk.config;

import cn.tolim.brainid.oapi.sdk.error.ConfigError;
import java.util.Locale;

/** Supported BrainID application protocols. */
public enum ProtocolType {
    OIDC,
    SAML,
    CAS,
    JWT,
    FORM;

    public static ProtocolType parse(String value) {
        if (value == null || value.trim().isEmpty()) {
            return OIDC;
        }
        String normalized = value.trim().toLowerCase(Locale.ROOT);
        return switch (normalized) {
            case "oidc" -> OIDC;
            case "saml" -> SAML;
            case "cas" -> CAS;
            case "jwt" -> JWT;
            case "form" -> FORM;
            default -> throw new ConfigError("invalid protocol: " + value);
        };
    }
}
