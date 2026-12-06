package cn.tolim.brainid.sso.devicetrust;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.util.Set;

// Enforcement stays off by default so deployments that never registered devices keep signing in.
@ConfigurationProperties(prefix = "brainid.device-trust")
public record DeviceTrustProperties(
        @DefaultValue("false") boolean enforce,
        @DefaultValue("BRAINID_TRUSTED_DEVICE") String cookieName,
        @DefaultValue("true") boolean cookieSecure,
        @DefaultValue("Lax") String cookieSameSite,
        @DefaultValue("31536000") long cookieMaxAgeSeconds) {

    private static final Set<String> SAME_SITE_VALUES = Set.of("Lax", "Strict", "None");

    public DeviceTrustProperties {
        if (cookieName == null || cookieName.isBlank()) {
            throw new IllegalStateException("brainid.device-trust.cookie-name must not be blank");
        }
        if (!SAME_SITE_VALUES.contains(cookieSameSite)) {
            throw new IllegalStateException(
                    "brainid.device-trust.cookie-same-site must be Lax, Strict or None but was "
                            + cookieSameSite);
        }
        if ("None".equals(cookieSameSite) && !cookieSecure) {
            throw new IllegalStateException(
                    "brainid.device-trust.cookie-secure must be true when cookie-same-site is None");
        }
        if (cookieMaxAgeSeconds < 1) {
            throw new IllegalStateException(
                    "brainid.device-trust.cookie-max-age-seconds must be positive but was "
                            + cookieMaxAgeSeconds);
        }
    }
}