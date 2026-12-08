package cn.tolim.brainid.protocol.oauth2.config;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.regex.Pattern;

import cn.tolim.brainid.communal.core.contract.ApiVersion;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("brainid.oauth2")
public record OAuth2ProtocolProperties(
        String issuer,
        String signingKeyId,
        String loginPage,
        String tokenName,
        boolean requireConsent,
        String consentPage) {

    public static final String DEFAULT_SIGNING_KEY_ID = "brainid-oauth2";
    public static final String DEFAULT_LOGIN_PAGE = "/login";

    private static final Pattern TOKEN_NAME_PATTERN = Pattern.compile("[A-Za-z0-9_.-]+");

    public OAuth2ProtocolProperties {
        issuer = normalizeIssuer(issuer);
        signingKeyId = signingKeyId == null || signingKeyId.isBlank()
                ? DEFAULT_SIGNING_KEY_ID
                : signingKeyId.strip();
        loginPage = normalizePage(loginPage, "login-page", DEFAULT_LOGIN_PAGE);
        if (tokenName != null && !TOKEN_NAME_PATTERN.matcher(tokenName).matches()) {
            throw new IllegalArgumentException(
                    "brainid.oauth2.token-name must match " + TOKEN_NAME_PATTERN.pattern()
                            + " but was " + tokenName);
        }
        consentPage = normalizePage(consentPage, "consent-page", ApiVersion.path("oauth2/consent"));
    }

    private static String normalizeIssuer(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("brainid.oauth2.issuer must not be blank");
        }
        String issuer = value.strip();
        while (issuer.endsWith("/")) {
            issuer = issuer.substring(0, issuer.length() - 1);
        }
        URI uri;
        try {
            uri = new URI(issuer);
        } catch (URISyntaxException e) {
            throw new IllegalArgumentException(
                    "brainid.oauth2.issuer must be an absolute http(s) URL but was " + value, e);
        }
        String scheme = uri.getScheme();
        boolean httpScheme = "http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme);
        if (!httpScheme || uri.getHost() == null || uri.getRawQuery() != null || uri.getRawFragment() != null) {
            throw new IllegalArgumentException(
                    "brainid.oauth2.issuer must be an absolute http(s) URL without query or fragment but was "
                            + value);
        }
        return issuer;
    }

    private static String normalizePage(String value, String field, String defaultValue) {
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        String page = value.strip();
        if (containsControlCharacter(page)) {
            throw new IllegalArgumentException("brainid.oauth2." + field + " contains a control character: " + value);
        }
        if (page.startsWith("/") && !page.startsWith("//")) {
            return page;
        }
        try {
            URI uri = new URI(page);
            String scheme = uri.getScheme();
            boolean httpScheme = "http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme);
            if (httpScheme && uri.getHost() != null) {
                return page;
            }
        } catch (URISyntaxException e) {
            throw new IllegalArgumentException(
                    "brainid.oauth2." + field + " must be a local path or absolute http(s) URL but was " + value, e);
        }
        throw new IllegalArgumentException(
                "brainid.oauth2." + field + " must be a local path or absolute http(s) URL but was " + value);
    }

    private static boolean containsControlCharacter(String value) {
        return value.chars().anyMatch(character -> character < 0x20 || character == 0x7f);
    }
}