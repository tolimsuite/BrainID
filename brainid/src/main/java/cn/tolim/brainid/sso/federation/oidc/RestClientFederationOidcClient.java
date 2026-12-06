package cn.tolim.brainid.sso.federation.oidc;

import cn.tolim.brainid.communal.core.error.ValidationException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

@Component
public class RestClientFederationOidcClient implements FederationOidcClient {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final RestClient restClient;

    public RestClientFederationOidcClient() {
        this(RestClient.builder());
    }

    RestClientFederationOidcClient(RestClient.Builder builder) {
        this.restClient = builder.build();
    }

    @Override
    public TokenResponse exchangeCode(FederationOidcIdp idp, String code, String redirectUri) {
        Map<String, String> form = new LinkedHashMap<>();
        form.put("grant_type", "authorization_code");
        form.put("code", code);
        form.put("redirect_uri", redirectUri);
        form.put("client_id", idp.clientId());
        form.put("client_secret", idp.clientSecret());
        String body;
        try {
            body = restClient.post()
                    .uri(idp.tokenEndpoint())
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(formBody(form))
                    .retrieve()
                    .body(String.class);
        } catch (RestClientException exception) {
            throw new ValidationException("OIDC_TOKEN_EXCHANGE_FAILED",
                    "The upstream identity provider rejected the authorization code", exception);
        }
        JsonNode tokenResponse = read(body);
        if (text(tokenResponse, "error") != null) {
            throw new ValidationException("OIDC_TOKEN_EXCHANGE_FAILED",
                    "The upstream identity provider rejected the authorization code");
        }
        String accessToken = text(tokenResponse, "access_token");
        String idToken = text(tokenResponse, "id_token");
        if (accessToken == null || idToken == null) {
            throw new ValidationException("OIDC_UPSTREAM_INVALID_RESPONSE",
                    "The upstream identity provider returned an unusable token response");
        }
        return new TokenResponse(accessToken, idToken);
    }

    @Override
    public String fetchJwks(String jwksUri) {
        String body;
        try {
            body = restClient.get().uri(jwksUri).retrieve().body(String.class);
        } catch (RestClientException exception) {
            throw new ValidationException("OIDC_UPSTREAM_UNAVAILABLE",
                    "The upstream identity provider key set could not be loaded", exception);
        }
        if (body == null || body.isBlank()) {
            throw new ValidationException("OIDC_UPSTREAM_INVALID_RESPONSE",
                    "The upstream identity provider key set is empty");
        }
        return body;
    }

    @Override
    public Map<String, Object> fetchUserInfo(FederationOidcIdp idp, String accessToken) {
        String body;
        try {
            body = restClient.get()
                    .uri(idp.userinfoEndpoint())
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .retrieve()
                    .body(String.class);
        } catch (RestClientException exception) {
            throw new ValidationException("OIDC_UPSTREAM_UNAVAILABLE",
                    "The upstream identity provider user profile could not be loaded", exception);
        }
        JsonNode profile = read(body);
        if (!profile.isObject()) {
            throw new ValidationException("OIDC_UPSTREAM_INVALID_RESPONSE",
                    "The upstream identity provider returned an unusable user profile");
        }
        return MAPPER.convertValue(profile, new TypeReference<Map<String, Object>>() {
        });
    }

    private static JsonNode read(String body) {
        if (body == null || body.isBlank()) {
            throw new ValidationException("OIDC_UPSTREAM_INVALID_RESPONSE",
                    "The upstream identity provider returned an empty response");
        }
        try {
            return MAPPER.readTree(body);
        } catch (JsonProcessingException exception) {
            throw new ValidationException("OIDC_UPSTREAM_INVALID_RESPONSE",
                    "The upstream identity provider returned an unreadable response", exception);
        }
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.path(field);
        return value.isTextual() && !value.asText().isBlank() ? value.asText() : null;
    }

    private static String formBody(Map<String, String> values) {
        return values.entrySet().stream()
                .map(entry -> URLEncoder.encode(entry.getKey(), StandardCharsets.UTF_8)
                        + "=" + URLEncoder.encode(entry.getValue(), StandardCharsets.UTF_8))
                .collect(Collectors.joining("&"));
    }
}