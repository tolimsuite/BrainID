package cn.tolim.brainid.protocol.cas.config;

import java.net.URI;
import java.time.Duration;
import java.util.Objects;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "brainid.cas")
public record CasProperties(
        @DefaultValue("/login") URI loginPage,
        URI defaultService,
        // Ticket records are retained for ticketTtl but can only be redeemed within serviceTicketTtl.
        @DefaultValue("PT10M") Duration ticketTtl,
        @DefaultValue("PT2M") Duration serviceTicketTtl,
        @DefaultValue("satoken") String tokenName) {

    public CasProperties {
        loginPage = requireLoginPage(loginPage);
        defaultService = requireOptionalHttpUrl("defaultService", defaultService);
        requirePositive("ticketTtl", ticketTtl);
        requirePositive("serviceTicketTtl", serviceTicketTtl);
        if (serviceTicketTtl.compareTo(ticketTtl) > 0) {
            throw new IllegalArgumentException(
                    "serviceTicketTtl " + serviceTicketTtl + " must not exceed ticketTtl " + ticketTtl);
        }
        if (tokenName == null || tokenName.isBlank()) {
            throw new IllegalArgumentException("tokenName must not be blank");
        }
    }

    private static URI requireLoginPage(URI loginPage) {
        Objects.requireNonNull(loginPage, "loginPage must not be null");
        if (loginPage.getRawFragment() != null) {
            throw new IllegalArgumentException("loginPage must not contain a fragment: " + loginPage);
        }
        if (loginPage.getScheme() != null) {
            return requireAbsoluteHttpUrl("loginPage", loginPage);
        }
        String value = loginPage.toString();
        if (!value.startsWith("/") || value.startsWith("//")) {
            throw new IllegalArgumentException("loginPage must be an absolute URL or a root-relative path: " + loginPage);
        }
        return loginPage;
    }

    private static URI requireOptionalHttpUrl(String name, URI uri) {
        return uri == null ? null : requireAbsoluteHttpUrl(name, uri);
    }

    private static URI requireAbsoluteHttpUrl(String name, URI uri) {
        String scheme = uri.getScheme();
        boolean http = "http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme);
        if (!http || uri.getHost() == null || uri.getRawFragment() != null) {
            throw new IllegalArgumentException(
                    name + " must be an absolute http(s) URL without a fragment: " + uri);
        }
        return uri;
    }

    private static void requirePositive(String name, Duration value) {
        if (value == null || value.isZero() || value.isNegative()) {
            throw new IllegalArgumentException(name + " must be positive but was " + value);
        }
    }
}