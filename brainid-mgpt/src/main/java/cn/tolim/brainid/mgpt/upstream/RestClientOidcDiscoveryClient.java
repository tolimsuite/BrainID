package cn.tolim.brainid.mgpt.upstream;

import cn.tolim.brainid.communal.core.error.ValidationException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class RestClientOidcDiscoveryClient implements OidcDiscoveryClient {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String WELL_KNOWN_PATH = "/.well-known/openid-configuration";

    private final RestClient restClient;

    public RestClientOidcDiscoveryClient() {
        this(RestClient.builder());
    }

    RestClientOidcDiscoveryClient(RestClient.Builder builder) {
        this.restClient = builder.build();
    }

    @Override
    public OidcDiscoveryDocument discover(String issuer) {
        String documentUrl = trimTrailingSlash(issuer) + WELL_KNOWN_PATH;
        String body;
        try {
            body = restClient.get().uri(documentUrl).retrieve().body(String.class);
        } catch (RestClientException exception) {
            throw new ValidationException("OIDC_DISCOVERY_FAILED",
                    "OpenID discovery failed for issuer " + issuer, exception);
        }
        if (body == null || body.isBlank()) {
            throw new ValidationException("OIDC_DISCOVERY_FAILED",
                    "OpenID discovery returned no document for issuer " + issuer);
        }
        JsonNode document;
        try {
            document = MAPPER.readTree(body);
        } catch (JsonProcessingException exception) {
            throw new ValidationException("OIDC_DISCOVERY_FAILED",
                    "OpenID discovery returned an unreadable document for issuer " + issuer,
                    exception);
        }
        String authorizationEndpoint = text(document, "authorization_endpoint");
        String tokenEndpoint = text(document, "token_endpoint");
        String jwksUri = text(document, "jwks_uri");
        if (authorizationEndpoint == null || tokenEndpoint == null || jwksUri == null) {
            throw new ValidationException("OIDC_DISCOVERY_FAILED",
                    "OpenID discovery document is missing required endpoints for issuer "
                            + issuer);
        }
        return new OidcDiscoveryDocument(
                authorizationEndpoint,
                tokenEndpoint,
                text(document, "userinfo_endpoint"),
                jwksUri);
    }

    private static String trimTrailingSlash(String issuer) {
        String trimmed = issuer.trim();
        return trimmed.endsWith("/")
                ? trimmed.substring(0, trimmed.length() - 1) : trimmed;
    }

    private static String text(JsonNode document, String field) {
        JsonNode value = document.path(field);
        if (!value.isTextual() || value.asText().isBlank()) {
            return null;
        }
        return value.asText();
    }
}