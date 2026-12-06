package cn.tolim.brainid.platform.sdk.client;

import cn.tolim.brainid.platform.sdk.oidc.OidcClientAuthentication;
import cn.tolim.brainid.platform.sdk.oidc.Pkce;
import cn.tolim.brainid.platform.sdk.oidc.model.OidcAuthorizationRequest;
import cn.tolim.brainid.platform.sdk.oidc.model.OidcConfiguration;
import cn.tolim.brainid.platform.sdk.oidc.model.OidcIdToken;
import cn.tolim.brainid.platform.sdk.oidc.model.OidcTokenSet;
import cn.tolim.brainid.platform.sdk.oidc.model.OidcUserInfo;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class BrainIdOidcClient implements BrainIdOidcOperations {

    private static final Duration DISCOVERY_CONNECT_TIMEOUT = Duration.ofSeconds(2);
    private static final Duration DISCOVERY_REQUEST_TIMEOUT = Duration.ofSeconds(5);
    private static final String USER_AGENT = "brainid-platform-sdk-oauth/0.1.0";

    private final OidcConfiguration configuration;
    private final String clientId;
    private final String clientSecret;
    private final OidcClientAuthentication authentication;
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final Duration requestTimeout;
    private final String userAgent;
    private final Clock clock;
    private final OidcJwtVerifier jwtVerifier;

    private BrainIdOidcClient(
            Builder builder, OidcClientAuthentication authentication) {
        this.configuration = builder.configuration;
        this.clientId = builder.clientId;
        this.clientSecret = builder.clientSecret;
        this.authentication = authentication;
        this.requestTimeout = builder.requestTimeout;
        this.userAgent = builder.userAgent;
        this.clock = builder.clock;
        this.httpClient = OidcHttp.httpClient(builder.connectTimeout);
        this.objectMapper = OidcHttp.objectMapper();
        OidcJwksProvider jwksProvider = new OidcJwksProvider(
                configuration.jwksUri(),
                httpClient,
                objectMapper,
                requestTimeout,
                userAgent,
                builder.jwksCacheTtl,
                clock);
        this.jwtVerifier = new OidcJwtVerifier(
                jwksProvider,
                configuration,
                clientId,
                clock,
                builder.clockSkew);
    }

    public static OidcConfiguration discover(URI discoveryUri) {
        return discover(discoveryUri, null);
    }

    public static OidcConfiguration discover(URI discoveryUri, String clientId) {
        if (discoveryUri == null || !discoveryUri.isAbsolute()) {
            throw new IllegalArgumentException("discoveryUri must be an absolute URI");
        }
        if (discoveryUri.getRawFragment() != null) {
            throw new IllegalArgumentException(
                    "discoveryUri must not contain a fragment");
        }
        URI uri = clientId == null || clientId.isBlank()
                ? discoveryUri
                : URI.create(OidcHttp.appendQuery(
                        discoveryUri, Map.of("client_id", clientId)));
        ObjectMapper objectMapper = OidcHttp.objectMapper();
        HttpClient httpClient = OidcHttp.httpClient(DISCOVERY_CONNECT_TIMEOUT);
        HttpRequest request = HttpRequest.newBuilder(uri)
                .timeout(DISCOVERY_REQUEST_TIMEOUT)
                .header("Accept", "application/json")
                .header("User-Agent", USER_AGENT)
                .GET()
                .build();
        HttpResponse<String> response = send(httpClient, request, "OIDC discovery");
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw httpError(objectMapper, response);
        }
        String body = response.body();
        if (body == null || body.isBlank()) {
            throw BrainIdOidcException.protocol("OIDC discovery response is empty", null);
        }
        try {
            OidcConfiguration configuration = objectMapper.readValue(
                    body, OidcConfiguration.class);
            if (configuration == null) {
                throw BrainIdOidcException.protocol(
                        "OIDC discovery response is empty", null);
            }
            return configuration;
        } catch (JsonProcessingException | IllegalArgumentException exception) {
            throw BrainIdOidcException.protocol(
                    "OIDC discovery response is invalid", exception);
        }
    }

    public static Builder builder(OidcConfiguration configuration) {
        return new Builder(configuration);
    }

    public String authorizationUrl(OidcAuthorizationRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("request is required");
        }
        if (authentication == OidcClientAuthentication.NONE
                && !hasText(request.codeVerifier())) {
            throw new IllegalArgumentException(
                    "codeVerifier is required for public clients");
        }
        if (hasText(request.codeVerifier())
                && !configuration.codeChallengeMethodsSupported().isEmpty()
                && !configuration.codeChallengeMethodsSupported().contains("S256")) {
            throw new IllegalArgumentException("OIDC provider does not support PKCE S256");
        }

        Map<String, String> parameters = new LinkedHashMap<>();
        parameters.put("response_type", "code");
        parameters.put("client_id", clientId);
        parameters.put("redirect_uri", request.redirectUri().toString());
        parameters.put("scope", String.join(" ", request.scopes()));
        parameters.put("state", request.state());
        if (hasText(request.nonce())) {
            parameters.put("nonce", request.nonce());
        }
        if (hasText(request.codeVerifier())) {
            parameters.put("code_challenge", Pkce.codeChallengeS256(request.codeVerifier()));
            parameters.put("code_challenge_method", "S256");
        }
        if (hasText(request.prompt())) {
            parameters.put("prompt", request.prompt());
        }
        if (hasText(request.loginHint())) {
            parameters.put("login_hint", request.loginHint());
        }
        if (request.maxAge() != null) {
            parameters.put("max_age", request.maxAge().toString());
        }
        return OidcHttp.appendQuery(configuration.authorizationEndpoint(), parameters);
    }

    public OidcTokenSet exchangeCode(
            String code, String codeVerifier, URI redirectUri) {
        String authorizationCode = OidcHttp.requireText(code, "code");
        if (redirectUri == null || !redirectUri.isAbsolute()) {
            throw new IllegalArgumentException("redirectUri must be an absolute URI");
        }
        if (authentication == OidcClientAuthentication.NONE
                && !hasText(codeVerifier)) {
            throw new IllegalArgumentException(
                    "codeVerifier is required for public clients");
        }
        Map<String, String> parameters = new LinkedHashMap<>();
        parameters.put("grant_type", "authorization_code");
        parameters.put("code", authorizationCode);
        parameters.put("redirect_uri", redirectUri.toString());
        if (hasText(codeVerifier)) {
            parameters.put("code_verifier", codeVerifier);
        }
        return token(parameters);
    }

    public OidcTokenSet refresh(String refreshToken) {
        return refresh(refreshToken, List.of());
    }

    public OidcTokenSet refresh(String refreshToken, List<String> scopes) {
        String token = OidcHttp.requireText(refreshToken, "refreshToken");
        Map<String, String> parameters = new LinkedHashMap<>();
        parameters.put("grant_type", "refresh_token");
        parameters.put("refresh_token", token);
        if (scopes != null && !scopes.isEmpty()) {
            parameters.put("scope", String.join(" ", scopes));
        }
        return token(parameters);
    }

    public OidcUserInfo userInfo(String accessToken) {
        String token = OidcHttp.requireText(accessToken, "accessToken");
        if (configuration.userinfoEndpoint() == null) {
            throw BrainIdOidcException.protocol(
                    "OIDC provider does not advertise a userinfo endpoint", null);
        }
        HttpRequest request = requestBuilder(configuration.userinfoEndpoint())
                .header("Authorization", "Bearer " + token)
                .GET()
                .build();
        HttpResponse<String> response = send(httpClient, request, "OIDC userinfo");
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw httpError(objectMapper, response);
        }
        String body = response.body();
        if (body == null || body.isBlank()) {
            throw BrainIdOidcException.protocol("OIDC userinfo response is empty", null);
        }
        String contentType = response.headers()
                .firstValue("Content-Type")
                .orElse("")
                .toLowerCase(Locale.ROOT);
        String trimmed = body.trim();
        if (contentType.contains("json") || trimmed.startsWith("{")) {
            Map<String, Object> claims = readClaims(trimmed);
            if (claims == null) {
                throw BrainIdOidcException.protocol(
                        "OIDC userinfo response is empty", null);
            }
            Object error = claims.get("error");
            if (error != null) {
                throw BrainIdOidcException.oauth(
                        response.statusCode(),
                        String.valueOf(error),
                        stringValue(claims.get("error_description")));
            }
            return new OidcUserInfo(claims);
        }
        if (trimmed.chars().filter(character -> character == '.').count() == 4) {
            throw BrainIdOidcException.protocol(
                    "Encrypted OIDC userinfo is not supported", null);
        }
        return jwtVerifier.verifyUserInfo(trimmed);
    }

    public OidcIdToken verifyIdToken(String idToken, String expectedNonce) {
        return jwtVerifier.verifyIdToken(idToken, expectedNonce);
    }

    public void revoke(String token, String tokenTypeHint) {
        String value = OidcHttp.requireText(token, "token");
        if (configuration.revocationEndpoint() == null) {
            throw BrainIdOidcException.protocol(
                    "OIDC provider does not advertise a revocation endpoint", null);
        }
        Map<String, String> parameters = new LinkedHashMap<>();
        parameters.put("token", value);
        if (hasText(tokenTypeHint)) {
            parameters.put("token_type_hint", tokenTypeHint);
        }
        HttpRequest request = formRequest(
                configuration.revocationEndpoint(), parameters).build();
        HttpResponse<String> response = send(httpClient, request, "OIDC revocation");
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw httpError(objectMapper, response);
        }
        String body = response.body();
        if (body == null || body.isBlank()) {
            return;
        }
        try {
            OidcErrorResponse errorResponse = objectMapper.readValue(
                    body, OidcErrorResponse.class);
            String error = errorResponse == null ? null : errorResponse.error();
            if (!hasText(error) && errorResponse != null) {
                error = errorResponse.code();
            }
            if (hasText(error)) {
                throw BrainIdOidcException.oauth(
                        response.statusCode(),
                        error,
                        errorResponse.resolvedDescription());
            }
        } catch (JsonProcessingException exception) {
            throw BrainIdOidcException.protocol(
                    "OIDC revocation response is invalid", exception);
        }
    }

    public URI endSessionUrl(
            String idToken, URI postLogoutRedirectUri, String state) {
        if (configuration.endSessionEndpoint() == null) {
            throw BrainIdOidcException.protocol(
                    "OIDC provider does not advertise an end-session endpoint", null);
        }
        if (postLogoutRedirectUri != null && !postLogoutRedirectUri.isAbsolute()) {
            throw new IllegalArgumentException(
                    "postLogoutRedirectUri must be an absolute URI");
        }
        Map<String, String> parameters = new LinkedHashMap<>();
        if (hasText(idToken)) {
            parameters.put("id_token_hint", idToken);
        }
        if (postLogoutRedirectUri != null) {
            parameters.put("post_logout_redirect_uri", postLogoutRedirectUri.toString());
        }
        if (hasText(state)) {
            parameters.put("state", state);
        }
        return URI.create(OidcHttp.appendQuery(
                configuration.endSessionEndpoint(), parameters));
    }

    public OidcConfiguration configuration() {
        return configuration;
    }

    public String clientId() {
        return clientId;
    }

    private OidcTokenSet token(Map<String, String> parameters) {
        HttpRequest request = formRequest(
                configuration.tokenEndpoint(), parameters).build();
        HttpResponse<String> response = send(httpClient, request, "OIDC token");
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw httpError(objectMapper, response);
        }
        String body = response.body();
        if (body == null || body.isBlank()) {
            throw BrainIdOidcException.protocol("OIDC token response is empty", null);
        }
        OidcTokenResponse tokenResponse;
        try {
            tokenResponse = objectMapper.readValue(body, OidcTokenResponse.class);
        } catch (JsonProcessingException exception) {
            throw BrainIdOidcException.protocol(
                    "OIDC token response is invalid", exception);
        }
        if (tokenResponse == null) {
            throw BrainIdOidcException.protocol(
                    "OIDC token response is empty", null);
        }
        if (hasText(tokenResponse.error())) {
            throw BrainIdOidcException.oauth(
                    response.statusCode(),
                    tokenResponse.error(),
                    tokenResponse.errorDescription());
        }
        if (!hasText(tokenResponse.accessToken())) {
            throw BrainIdOidcException.protocol(
                    "OIDC token response has no access token", null);
        }
        if (tokenResponse.expiresIn() != null && tokenResponse.expiresIn() < 0) {
            throw BrainIdOidcException.protocol(
                    "OIDC token response has a negative expires_in", null);
        }
        Instant issuedAt = clock.instant();
        Instant expiresAt = tokenResponse.expiresIn() == null
                ? null
                : issuedAt.plusSeconds(tokenResponse.expiresIn());
        return new OidcTokenSet(
                tokenResponse.accessToken(),
                tokenResponse.tokenType(),
                tokenResponse.refreshToken(),
                tokenResponse.idToken(),
                tokenResponse.scope(),
                tokenResponse.expiresIn(),
                issuedAt,
                expiresAt);
    }

    private HttpRequest.Builder formRequest(
            URI endpoint, Map<String, String> parameters) {
        Map<String, String> form = new LinkedHashMap<>(parameters);
        HttpRequest.Builder builder = requestBuilder(endpoint)
                .header("Content-Type", "application/x-www-form-urlencoded");
        switch (authentication) {
            case CLIENT_SECRET_BASIC -> builder.header(
                    "Authorization", OidcHttp.basic(clientId, clientSecret));
            case CLIENT_SECRET_POST -> {
                form.put("client_id", clientId);
                form.put("client_secret", clientSecret);
            }
            case NONE -> form.put("client_id", clientId);
        }
        return builder.POST(HttpRequest.BodyPublishers.ofString(
                OidcHttp.formEncode(form), StandardCharsets.UTF_8));
    }

    private HttpRequest.Builder requestBuilder(URI endpoint) {
        return HttpRequest.newBuilder(endpoint)
                .timeout(requestTimeout)
                .header("Accept", "application/json")
                .header("User-Agent", userAgent);
    }

    private Map<String, Object> readClaims(String body) {
        try {
            return objectMapper.readValue(
                    body, new TypeReference<Map<String, Object>>() {
                    });
        } catch (JsonProcessingException exception) {
            throw BrainIdOidcException.protocol(
                    "OIDC userinfo response is invalid", exception);
        }
    }

    private static HttpResponse<String> send(
            HttpClient httpClient, HttpRequest request, String operation) {
        try {
            return httpClient.send(
                    request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw BrainIdOidcException.transport(operation + " was interrupted", exception);
        } catch (IOException exception) {
            throw BrainIdOidcException.transport(operation + " failed", exception);
        }
    }

    private static BrainIdOidcException httpError(
            ObjectMapper objectMapper, HttpResponse<String> response) {
        String body = response.body();
        if (body == null || body.isBlank()) {
            return BrainIdOidcException.http(response.statusCode(), null);
        }
        try {
            return BrainIdOidcException.http(
                    response.statusCode(),
                    objectMapper.readValue(body, OidcErrorResponse.class));
        } catch (JsonProcessingException exception) {
            return BrainIdOidcException.http(response.statusCode(), null, exception);
        }
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private static String stringValue(Object value) {
        return value == null ? null : value.toString();
    }

    public static final class Builder {

        private final OidcConfiguration configuration;
        private String clientId;
        private String clientSecret;
        private OidcClientAuthentication authentication;
        private Duration connectTimeout = Duration.ofSeconds(2);
        private Duration requestTimeout = Duration.ofSeconds(5);
        private Duration clockSkew = Duration.ofSeconds(60);
        private Duration jwksCacheTtl = Duration.ofMinutes(5);
        private String userAgent = USER_AGENT;
        private Clock clock = Clock.systemUTC();

        private Builder(OidcConfiguration configuration) {
            if (configuration == null) {
                throw new IllegalArgumentException("configuration is required");
            }
            this.configuration = configuration;
        }

        public Builder clientId(String clientId) {
            this.clientId = clientId;
            return this;
        }

        public Builder clientSecret(String clientSecret) {
            this.clientSecret = clientSecret;
            return this;
        }

        public Builder authentication(OidcClientAuthentication authentication) {
            this.authentication = authentication;
            return this;
        }

        public Builder connectTimeout(Duration connectTimeout) {
            this.connectTimeout = requirePositive(connectTimeout, "connectTimeout");
            return this;
        }

        public Builder requestTimeout(Duration requestTimeout) {
            this.requestTimeout = requirePositive(requestTimeout, "requestTimeout");
            return this;
        }

        public Builder clockSkew(Duration clockSkew) {
            if (clockSkew == null || clockSkew.isNegative()) {
                throw new IllegalArgumentException("clockSkew must not be negative");
            }
            this.clockSkew = clockSkew;
            return this;
        }

        public Builder jwksCacheTtl(Duration jwksCacheTtl) {
            this.jwksCacheTtl = requirePositive(jwksCacheTtl, "jwksCacheTtl");
            return this;
        }

        public Builder userAgent(String userAgent) {
            this.userAgent = OidcHttp.requireText(userAgent, "userAgent");
            return this;
        }

        public Builder clock(Clock clock) {
            if (clock == null) {
                throw new IllegalArgumentException("clock is required");
            }
            this.clock = clock;
            return this;
        }

        public BrainIdOidcClient build() {
            String requiredClientId = OidcHttp.requireText(clientId, "clientId");
            this.clientId = requiredClientId;
            OidcClientAuthentication method = authentication == null
                    ? (clientSecret == null
                            ? OidcClientAuthentication.NONE
                            : OidcClientAuthentication.CLIENT_SECRET_BASIC)
                    : authentication;
            if (method != OidcClientAuthentication.NONE
                    && (clientSecret == null || clientSecret.isBlank())) {
                throw new IllegalArgumentException(
                        "clientSecret is required for " + method);
            }
            if (method == OidcClientAuthentication.NONE && clientSecret != null) {
                throw new IllegalArgumentException(
                        "clientSecret must not be set when authentication is NONE");
            }
            return new BrainIdOidcClient(this, method);
        }

        private static Duration requirePositive(Duration value, String name) {
            if (value == null || value.isZero() || value.isNegative()) {
                throw new IllegalArgumentException(name + " must be positive");
            }
            return value;
        }
    }
}
