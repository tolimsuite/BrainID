package cn.tolim.brainid.protocol.saml2.config;

import java.net.URI;
import java.net.URISyntaxException;
import java.time.Duration;
import java.util.Objects;

import cn.tolim.brainid.communal.core.contract.ApiVersion;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "brainid.saml2")
public record SamlProperties(
        @DefaultValue("urn:brainid:saml2:idp") String idpEntityId,
        URI baseUrl,
        URI ssoUrl,
        URI sloUrl,
        URI metadataUrl,
        @DefaultValue("brainid-saml2-idp") String signingKeyId,
        @DefaultValue("/login") URI loginPage,
        @DefaultValue("satoken") String tokenName,
        @DefaultValue("PT5M") Duration assertionTtl,
        @DefaultValue("PT15M") Duration requestTtl,
        @DefaultValue("PT2M") Duration clockSkew,
        @DefaultValue("false") boolean requireSignedAuthnRequest) {

    public static final String SSO_PATH = "saml2/sso";
    public static final String SLO_PATH = "saml2/slo";
    public static final String METADATA_PATH = "saml2/metadata";
    public static final String RETURN_URL_PARAMETER = "returnUrl";
    public static final String CONFIRMED_REQUEST_PARAMETER = "requestId";

    public SamlProperties {
        if (idpEntityId == null || idpEntityId.isBlank()) {
            throw new IllegalArgumentException("idpEntityId must not be blank");
        }
        baseUrl = optionalAbsoluteHttpUrl("baseUrl", baseUrl);
        ssoUrl = optionalAbsoluteHttpUrl("ssoUrl", ssoUrl);
        sloUrl = optionalAbsoluteHttpUrl("sloUrl", sloUrl);
        metadataUrl = optionalAbsoluteHttpUrl("metadataUrl", metadataUrl);
        if (baseUrl == null && (ssoUrl == null || sloUrl == null || metadataUrl == null)) {
            throw new IllegalArgumentException(
                    "baseUrl or the explicit ssoUrl, sloUrl and metadataUrl must be configured");
        }
        if (signingKeyId == null || signingKeyId.isBlank()) {
            throw new IllegalArgumentException("signingKeyId must not be blank");
        }
        loginPage = loginPage(loginPage);
        if (tokenName == null || tokenName.isBlank()) {
            throw new IllegalArgumentException("tokenName must not be blank");
        }
        requirePositive("assertionTtl", assertionTtl);
        requirePositive("requestTtl", requestTtl);
        if (clockSkew == null || clockSkew.isNegative()) {
            throw new IllegalArgumentException("clockSkew must not be negative but was " + clockSkew);
        }
    }

    public URI ssoUri() {
        return ssoUrl == null ? derive(SSO_PATH) : ssoUrl;
    }

    public URI sloUri() {
        return sloUrl == null ? derive(SLO_PATH) : sloUrl;
    }

    public URI metadataUri() {
        return metadataUrl == null ? derive(METADATA_PATH) : metadataUrl;
    }

    private URI derive(String relative) {
        return URI.create(stripTrailingSlash(baseUrl) + ApiVersion.path(relative));
    }

    private static String stripTrailingSlash(URI baseUrl) {
        String value = baseUrl.toString();
        while (value.endsWith("/")) {
            value = value.substring(0, value.length() - 1);
        }
        return value;
    }

    private static URI loginPage(URI loginPage) {
        Objects.requireNonNull(loginPage, "loginPage must not be null");
        if (loginPage.getRawFragment() != null) {
            throw new IllegalArgumentException("loginPage must not contain a fragment: " + loginPage);
        }
        if (loginPage.getScheme() != null) {
            return requireAbsoluteHttpUrl("loginPage", loginPage);
        }
        String value = loginPage.toString();
        if (!value.startsWith("/") || value.startsWith("//")) {
            throw new IllegalArgumentException(
                    "loginPage must be an absolute URL or a root-relative path: " + loginPage);
        }
        return loginPage;
    }

    private static URI optionalAbsoluteHttpUrl(String name, URI value) {
        return value == null ? null : requireAbsoluteHttpUrl(name, value);
    }

    private static URI requireAbsoluteHttpUrl(String name, URI value) {
        String scheme = value.getScheme();
        boolean http = "http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme);
        if (!http || value.getHost() == null || value.getRawFragment() != null) {
            throw new IllegalArgumentException(
                    name + " must be an absolute http(s) URL without a fragment: " + value);
        }
        return normalize(value);
    }

    private static URI normalize(URI value) {
        try {
            return new URI(value.getScheme(), value.getUserInfo(), value.getHost(), value.getPort(),
                    value.getPath(), value.getQuery(), null);
        } catch (URISyntaxException e) {
            throw new IllegalArgumentException("cannot normalize URL: " + value, e);
        }
    }

    private static void requirePositive(String name, Duration value) {
        if (value == null || value.isZero() || value.isNegative()) {
            throw new IllegalArgumentException(name + " must be positive but was " + value);
        }
    }
}