package cn.tolim.brainid.platform.sdk.client;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.ECKey;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.text.ParseException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

final class OidcJwksProvider {

    private final URI jwksUri;
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final Duration requestTimeout;
    private final String userAgent;
    private final Duration cacheTtl;
    private final Clock clock;

    private volatile JWKSet cachedKeys;
    private volatile Instant fetchedAt;

    OidcJwksProvider(
            URI jwksUri,
            HttpClient httpClient,
            ObjectMapper objectMapper,
            Duration requestTimeout,
            String userAgent,
            Duration cacheTtl,
            Clock clock) {
        this.jwksUri = jwksUri;
        this.httpClient = httpClient;
        this.objectMapper = objectMapper;
        this.requestTimeout = requestTimeout;
        this.userAgent = userAgent;
        this.cacheTtl = cacheTtl;
        this.clock = clock;
    }

    List<JWK> candidates(String keyId, JWSAlgorithm algorithm) {
        List<JWK> candidates = matching(keys(false), keyId, algorithm);
        if (candidates.isEmpty()) {
            candidates = matching(keys(true), keyId, algorithm);
        }
        if (candidates.isEmpty()) {
            throw BrainIdOidcException.protocol(
                    "JWKS does not contain a key for kid " + keyId
                            + " and algorithm " + algorithm.getName(),
                    null);
        }
        return candidates;
    }

    private synchronized JWKSet keys(boolean force) {
        Instant now = clock.instant();
        if (!force
                && cachedKeys != null
                && fetchedAt != null
                && fetchedAt.plus(cacheTtl).isAfter(now)) {
            return cachedKeys;
        }
        JWKSet keys = fetch();
        cachedKeys = keys;
        fetchedAt = now;
        return keys;
    }

    private JWKSet fetch() {
        HttpRequest request = HttpRequest.newBuilder(jwksUri)
                .timeout(requestTimeout)
                .header("Accept", "application/json")
                .header("User-Agent", userAgent)
                .GET()
                .build();
        HttpResponse<String> response;
        try {
            response = httpClient.send(
                    request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw BrainIdOidcException.transport("JWKS request was interrupted", exception);
        } catch (IOException exception) {
            throw BrainIdOidcException.transport("JWKS request failed", exception);
        }
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw httpError(response);
        }
        String body = response.body();
        if (body == null || body.isBlank()) {
            throw BrainIdOidcException.protocol("JWKS response body is empty", null);
        }
        try {
            JWKSet keys = JWKSet.parse(body);
            if (keys.getKeys().isEmpty()) {
                throw BrainIdOidcException.protocol("JWKS response contains no keys", null);
            }
            return keys;
        } catch (ParseException exception) {
            throw BrainIdOidcException.protocol("JWKS response is invalid", exception);
        }
    }

    private BrainIdOidcException httpError(HttpResponse<String> response) {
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

    private static List<JWK> matching(
            JWKSet keys, String keyId, JWSAlgorithm algorithm) {
        if (keyId == null || keyId.isBlank()) {
            return keys.getKeys().stream()
                    .filter(key -> supports(key, algorithm))
                    .toList();
        }
        return keys.getKeys().stream()
                .filter(key -> keyId.equals(key.getKeyID()))
                .filter(key -> supports(key, algorithm))
                .toList();
    }

    private static boolean supports(JWK key, JWSAlgorithm algorithm) {
        if (key instanceof RSAKey) {
            return JWSAlgorithm.Family.RSA.contains(algorithm);
        }
        if (key instanceof ECKey) {
            return JWSAlgorithm.Family.EC.contains(algorithm);
        }
        return false;
    }
}
