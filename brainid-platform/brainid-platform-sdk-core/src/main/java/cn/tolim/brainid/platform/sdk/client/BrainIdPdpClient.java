package cn.tolim.brainid.platform.sdk.client;

import cn.tolim.brainid.platform.sdk.model.AuthorizationCheckRequest;
import cn.tolim.brainid.platform.sdk.model.AuthorizationCheckResponse;
import cn.tolim.brainid.platform.sdk.model.AuthorizationSnapshotResponse;
import cn.tolim.brainid.platform.sdk.model.PdpProblem;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

public final class BrainIdPdpClient implements BrainIdPdpOperations {

    private static final String AUTHORIZATIONS_PATH =
            "/apis/brainid.tolim.cn/v1alpha1/api/oauth/v20/authorizations";
    private static final int MIN_SNAPSHOT_LIMIT = 1;
    private static final int MAX_SNAPSHOT_LIMIT = 500;

    private final String baseUrl;
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final Duration requestTimeout;
    private final String userAgent;

    private BrainIdPdpClient(Builder builder) {
        this.baseUrl = builder.baseUrl;
        this.requestTimeout = builder.requestTimeout;
        this.userAgent = builder.userAgent;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(builder.connectTimeout)
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
        this.objectMapper = JsonMapper.builder()
                .addModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .build();
    }

    public static Builder builder(String baseUrl) {
        return new Builder(baseUrl);
    }

    public AuthorizationCheckResponse check(
            String accessToken, AuthorizationCheckRequest request) {
        String token = requireAccessToken(accessToken);
        if (request == null) {
            throw new IllegalArgumentException("request is required");
        }
        HttpRequest httpRequest = requestBuilder(AUTHORIZATIONS_PATH + "/check", token)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(serialize(request), StandardCharsets.UTF_8))
                .build();
        return send(httpRequest, AuthorizationCheckResponse.class);
    }

    public AuthorizationSnapshotResponse snapshot(String accessToken) {
        return snapshot(accessToken, MAX_SNAPSHOT_LIMIT);
    }

    public AuthorizationSnapshotResponse snapshot(String accessToken, int limit) {
        if (limit < MIN_SNAPSHOT_LIMIT || limit > MAX_SNAPSHOT_LIMIT) {
            throw new IllegalArgumentException("limit must be between 1 and 500");
        }
        String token = requireAccessToken(accessToken);
        HttpRequest httpRequest = requestBuilder(
                AUTHORIZATIONS_PATH + "?limit=" + limit, token)
                .GET()
                .build();
        return send(httpRequest, AuthorizationSnapshotResponse.class);
    }

    private HttpRequest.Builder requestBuilder(String path, String accessToken) {
        return HttpRequest.newBuilder(URI.create(baseUrl + path))
                .timeout(requestTimeout)
                .header("Authorization", "Bearer " + accessToken)
                .header("Accept", "application/json")
                .header("User-Agent", userAgent);
    }

    private <T> T send(HttpRequest request, Class<T> responseType) {
        HttpResponse<String> response;
        try {
            response = httpClient.send(
                    request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw BrainIdPdpException.transport(
                    "BrainID PDP request was interrupted", exception);
        } catch (IOException exception) {
            throw BrainIdPdpException.transport("BrainID PDP request failed", exception);
        }

        int statusCode = response.statusCode();
        if (statusCode < 200 || statusCode >= 300) {
            throw httpError(response);
        }
        try {
            return objectMapper.readValue(response.body(), responseType);
        } catch (JsonProcessingException exception) {
            throw BrainIdPdpException.protocol(
                    "BrainID PDP returned an invalid response", exception);
        }
    }

    private BrainIdPdpException httpError(HttpResponse<String> response) {
        String body = response.body();
        if (body == null || body.isBlank()) {
            return BrainIdPdpException.http(response.statusCode(), null);
        }
        try {
            return BrainIdPdpException.http(
                    response.statusCode(), objectMapper.readValue(body, PdpProblem.class));
        } catch (JsonProcessingException exception) {
            return BrainIdPdpException.http(response.statusCode(), null, exception);
        }
    }

    private String serialize(AuthorizationCheckRequest request) {
        try {
            return objectMapper.writeValueAsString(request);
        } catch (JsonProcessingException exception) {
            throw new IllegalArgumentException("request could not be serialized", exception);
        }
    }

    private static String requireAccessToken(String accessToken) {
        if (accessToken == null || accessToken.isBlank()) {
            throw new IllegalArgumentException("accessToken is required");
        }
        if (accessToken.chars().anyMatch(Character::isWhitespace)) {
            throw new IllegalArgumentException("accessToken must not contain whitespace");
        }
        return accessToken;
    }

    private static String normalizeBaseUrl(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("baseUrl is required");
        }
        String trimmed = value.trim();
        URI uri;
        try {
            uri = URI.create(trimmed);
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("baseUrl is invalid: " + value, exception);
        }
        String scheme = uri.getScheme();
        if (scheme == null
                || (!scheme.equalsIgnoreCase("http") && !scheme.equalsIgnoreCase("https"))) {
            throw new IllegalArgumentException("baseUrl must use http or https: " + value);
        }
        if (uri.getHost() == null || uri.getHost().isBlank()) {
            throw new IllegalArgumentException("baseUrl must contain a host: " + value);
        }
        if (uri.getUserInfo() != null) {
            throw new IllegalArgumentException("baseUrl must not contain user info: " + value);
        }
        if (uri.getRawQuery() != null || uri.getRawFragment() != null) {
            throw new IllegalArgumentException(
                    "baseUrl must not contain a query or fragment: " + value);
        }
        String normalized = trimmed;
        while (normalized.endsWith("/")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        return normalized;
    }

    private static Duration requirePositive(Duration value, String name) {
        if (value == null || value.isZero() || value.isNegative()) {
            throw new IllegalArgumentException(name + " must be positive");
        }
        return value;
    }

    public static final class Builder {

        private final String baseUrl;
        private Duration connectTimeout = Duration.ofSeconds(2);
        private Duration requestTimeout = Duration.ofSeconds(5);
        private String userAgent = "brainid-platform-sdk-core/0.1.0";

        private Builder(String baseUrl) {
            this.baseUrl = normalizeBaseUrl(baseUrl);
        }

        public Builder connectTimeout(Duration connectTimeout) {
            this.connectTimeout = requirePositive(connectTimeout, "connectTimeout");
            return this;
        }

        public Builder requestTimeout(Duration requestTimeout) {
            this.requestTimeout = requirePositive(requestTimeout, "requestTimeout");
            return this;
        }

        public Builder userAgent(String userAgent) {
            if (userAgent == null || userAgent.isBlank()) {
                throw new IllegalArgumentException("userAgent is required");
            }
            this.userAgent = userAgent;
            return this;
        }

        public BrainIdPdpClient build() {
            return new BrainIdPdpClient(this);
        }
    }
}
