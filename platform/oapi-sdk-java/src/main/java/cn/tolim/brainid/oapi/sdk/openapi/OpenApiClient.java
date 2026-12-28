package cn.tolim.brainid.oapi.sdk.openapi;

import cn.tolim.brainid.oapi.sdk.config.Config;
import cn.tolim.brainid.oapi.sdk.crypto.Json;
import cn.tolim.brainid.oapi.sdk.crypto.UrlCodec;
import cn.tolim.brainid.oapi.sdk.error.ConfigError;
import cn.tolim.brainid.oapi.sdk.error.InvalidRequest;
import cn.tolim.brainid.oapi.sdk.error.OpenApiError;
import cn.tolim.brainid.oapi.sdk.model.AccessToken;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/** BrainID Open API client: application token management and generic authenticated requests. */
public class OpenApiClient {
    private final String baseUrl;
    private final String clientId;
    private final String clientSecret;
    private final Clock clock;
    private final Duration timeout;
    private final HttpClient httpClient;
    private final Object tokenLock = new Object();
    private volatile AccessToken cachedToken;

    public OpenApiClient(Config config) {
        this(config, Clock.systemUTC());
    }

    public OpenApiClient(Config config, Clock clock) {
        this(config == null ? null : config.getOpenApiBaseUrl(),
                config == null ? null : config.getClientId(),
                config == null ? null : config.getClientSecret(),
                config == null ? 10 : config.getHttpTimeoutSeconds(),
                clock);
    }

    public OpenApiClient(String baseUrl, String clientId, String clientSecret) {
        this(baseUrl, clientId, clientSecret, 10, Clock.systemUTC());
    }

    public OpenApiClient(String baseUrl, String clientId, String clientSecret, int timeoutSeconds) {
        this(baseUrl, clientId, clientSecret, timeoutSeconds, Clock.systemUTC());
    }

    public OpenApiClient(String baseUrl, String clientId, String clientSecret,
                                int timeoutSeconds, Clock clock) {
        if (baseUrl == null || baseUrl.trim().isEmpty()) {
            throw new ConfigError("openapi base_url is required");
        }
        String normalized = baseUrl.trim();
        while (normalized.endsWith("/")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        validateBaseUrl(normalized);
        if (clientId == null || clientId.trim().isEmpty()) {
            throw new ConfigError("client_id is required");
        }
        if (clientSecret == null || clientSecret.isEmpty()) {
            throw new ConfigError("client_secret is required");
        }
        this.baseUrl = normalized;
        this.clientId = clientId.trim();
        this.clientSecret = clientSecret;
        this.clock = clock == null ? Clock.systemUTC() : clock;
        this.timeout = Duration.ofSeconds(Math.max(1, timeoutSeconds));
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(timeout)
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
    }

    private static void validateBaseUrl(String value) {
        try {
            URI uri = new URI(value);
            String scheme = uri.getScheme();
            if (!uri.isAbsolute() || scheme == null
                    || (!scheme.equalsIgnoreCase("http") && !scheme.equalsIgnoreCase("https"))
                    || uri.getHost() == null || uri.getHost().isEmpty()) {
                throw new ConfigError("invalid openapi base_url");
            }
        } catch (URISyntaxException e) {
            throw new ConfigError("invalid openapi base_url");
        }
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    private long now() {
        return clock.instant().getEpochSecond();
    }

    private static final class RawResponse {
        private final int status;
        private final String body;

        RawResponse(int status, String body) {
            this.status = status;
            this.body = body == null ? "" : body;
        }
    }

    private RawResponse send(String method, String url, byte[] body, Map<String, String> headers) {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(timeout);
        HttpRequest.BodyPublisher publisher = body == null || body.length == 0
                ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofByteArray(body);
        builder.method(method.toUpperCase(Locale.ROOT), publisher);
        if (headers != null) {
            for (Map.Entry<String, String> entry : headers.entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null) {
                    builder.setHeader(entry.getKey(), entry.getValue());
                }
            }
        }
        try {
            HttpResponse<byte[]> response = httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofByteArray());
            return new RawResponse(response.statusCode(),
                    response.body() == null ? "" : new String(response.body(), StandardCharsets.UTF_8));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new OpenApiError(0, null, "request interrupted", null, e);
        } catch (IOException | IllegalArgumentException e) {
            throw new OpenApiError(0, null, "network error", null, e);
        }
    }

    private static boolean isSuccessful(int status) {
        return status >= 200 && status < 300;
    }

    private static String scalarString(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof String string) {
            return string;
        }
        if (value instanceof Number || value instanceof Boolean) {
            return String.valueOf(value);
        }
        return null;
    }

    private static Map<String, Object> parseObject(String text) {
        try {
            return Json.asObject(Json.parse(text));
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static String[] errorCodeAndMessage(String text) {
        Map<String, Object> map = parseObject(text);
        if (map == null) {
            return new String[]{null, null};
        }
        return new String[]{scalarString(map.get("code")), scalarString(map.get("msg"))};
    }

    private static boolean codeIsSuccess(String code) {
        return code == null || code.isEmpty() || "0".equals(code);
    }

    public AccessToken getAccessToken() {
        return getAccessToken(false);
    }

    public AccessToken getAccessToken(boolean forceRefresh) {
        if (!forceRefresh) {
            AccessToken current = cachedToken;
            if (current != null && now() < current.getExpiresAtUnix()) {
                return current;
            }
        }
        synchronized (tokenLock) {
            if (!forceRefresh) {
                AccessToken current = cachedToken;
                if (current != null && now() < current.getExpiresAtUnix()) {
                    return current;
                }
            }
            AccessToken fetched = fetchAccessToken();
            cachedToken = fetched;
            return fetched;
        }
    }

    private AccessToken fetchAccessToken() {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("client_id", clientId);
        payload.put("client_secret", clientSecret);
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("Content-Type", "application/json");
        headers.put("Accept", "application/json");
        RawResponse response = send("POST", baseUrl + "/auth/access_token",
                Json.stringifyBytes(payload), headers);
        return parseAccessTokenResponse(response);
    }

    private AccessToken parseAccessTokenResponse(RawResponse response) {
        Map<String, Object> map = parseObject(response.body);
        if (map == null) {
            if (!isSuccessful(response.status)) {
                throw new OpenApiError(response.status, null, "request failed", null);
            }
            throw new OpenApiError(response.status, null, "invalid response", null);
        }
        String code = scalarString(map.get("code"));
        String msg = scalarString(map.get("msg"));
        String token = Json.asString(map.get("access_token"));
        if (!isSuccessful(response.status)) {
            throw new OpenApiError(response.status, code, msg, null);
        }
        if (!codeIsSuccess(code) || token == null || token.isEmpty()) {
            throw new OpenApiError(response.status, code,
                    msg != null ? msg : "invalid access token response", null);
        }
        long expiresIn = 7200L;
        Object expiresInValue = map.get("expires_in");
        if (expiresInValue instanceof Number number) {
            expiresIn = number.longValue();
        } else if (expiresInValue instanceof String string && !string.trim().isEmpty()) {
            try {
                expiresIn = Long.parseLong(string.trim());
            } catch (NumberFormatException ignored) {
                expiresIn = 7200L;
            }
        }
        long now = now();
        long expiresAt = expiresIn <= 60 ? now + expiresIn : now + expiresIn - 60;
        return new AccessToken(token, expiresIn, expiresAt);
    }

    private RawResponse postJsonWithAppToken(String path, Object body, boolean includeBody) {
        String appToken = getAccessToken(false).getAccessToken();
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("x-brainid-access-token", appToken);
        headers.put("Accept", "application/json");
        byte[] bytes = new byte[0];
        if (includeBody) {
            headers.put("Content-Type", "application/json");
            bytes = Json.stringifyBytes(body);
        }
        return send("POST", baseUrl + path, bytes, headers);
    }

    private Map<String, Object> parseManagementResponse(RawResponse response) {
        Map<String, Object> map = parseObject(response.body);
        if (map == null) {
            if (!isSuccessful(response.status)) {
                throw new OpenApiError(response.status, null, "request failed", null);
            }
            throw new OpenApiError(response.status, null, "invalid response", null);
        }
        String code = scalarString(map.get("code"));
        String msg = scalarString(map.get("msg"));
        if (!isSuccessful(response.status)) {
            throw new OpenApiError(response.status, code, msg, null);
        }
        if (!codeIsSuccess(code)) {
            throw new OpenApiError(response.status, code, msg, null);
        }
        return map;
    }

    public Map<String, Object> introspectAccessToken() {
        return introspectAccessToken(null);
    }

    public Map<String, Object> introspectAccessToken(String token) {
        Map<String, Object> body = new LinkedHashMap<>();
        if (token != null) {
            body.put("token", token);
        }
        RawResponse response = postJsonWithAppToken("/auth/access_token/introspect", body, true);
        Map<String, Object> map = parseManagementResponse(response);
        Map<String, Object> result = Json.asObject(map.get("result"));
        if (result == null) {
            throw new OpenApiError(response.status, scalarString(map.get("code")),
                    "invalid response", null);
        }
        return new LinkedHashMap<>(result);
    }

    public boolean revokeAccessToken() {
        return revokeAccessToken(null);
    }

    public boolean revokeAccessToken(String token) {
        Map<String, Object> body = new LinkedHashMap<>();
        if (token != null) {
            body.put("token", token);
        }
        RawResponse response = postJsonWithAppToken("/auth/access_token/revoke", body, true);
        Map<String, Object> map = parseManagementResponse(response);
        Object result = map.get("result");
        return result instanceof Boolean bool && bool;
    }

    public AccessToken renewAccessToken() {
        String currentToken = getAccessToken(false).getAccessToken();
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("x-brainid-access-token", currentToken);
        headers.put("Accept", "application/json");
        synchronized (tokenLock) {
            RawResponse response = send("POST", baseUrl + "/auth/access_token/renew",
                    new byte[0], headers);
            AccessToken renewed = parseAccessTokenResponse(response);
            cachedToken = renewed;
            return renewed;
        }
    }

    public Object request(String method, String path) {
        return request(method, path, null, null, null, "app", null);
    }

    public Object request(String method, String path, Map<String, ?> query, Object jsonBody) {
        return request(method, path, query, jsonBody, null, "app", null);
    }

    public Object request(String method, String path, Map<String, ?> query, Object jsonBody,
                          String auth, String bearerToken) {
        return request(method, path, query, jsonBody, null, auth, bearerToken);
    }

    public Object request(String method, String path, Map<String, ?> query, Object jsonBody,
                          Map<String, String> headers, String auth, String bearerToken) {
        String authMode = auth == null || auth.isEmpty() ? "app" : auth.toLowerCase(Locale.ROOT);
        if (!authMode.equals("app") && !authMode.equals("user") && !authMode.equals("none")) {
            throw new InvalidRequest("unsupported auth mode: " + authMode);
        }
        if (authMode.equals("user") && (bearerToken == null || bearerToken.isEmpty())) {
            throw new InvalidRequest("bearer_token is required for auth=user");
        }
        String methodName = method == null || method.trim().isEmpty() ? "GET" : method.trim();
        String targetUrl = buildUrl(path, query);
        byte[] bodyBytes = jsonBody == null ? null : Json.stringifyBytes(jsonBody);

        if (authMode.equals("app")) {
            String token = getAccessToken(false).getAccessToken();
            RawResponse first = sendWithHeaders(methodName, targetUrl, bodyBytes, headers, token, null);
            if (first.status == 401) {
                String refreshed = getAccessToken(true).getAccessToken();
                RawResponse retry = sendWithHeaders(methodName, targetUrl, bodyBytes, headers, refreshed, null);
                return handleGenericResponse(retry);
            }
            return handleGenericResponse(first);
        }
        RawResponse response = sendWithHeaders(methodName, targetUrl, bodyBytes, headers,
                null, authMode.equals("user") ? bearerToken : null);
        return handleGenericResponse(response);
    }

    private String buildUrl(String path, Map<String, ?> query) {
        String rawPath = path == null ? "" : path;
        String target;
        if (rawPath.startsWith("http://") || rawPath.startsWith("https://")) {
            target = rawPath;
        } else {
            String suffix = rawPath.startsWith("/") ? rawPath : "/" + rawPath;
            target = baseUrl + suffix;
        }
        String queryString = UrlCodec.buildQuery(query);
        if (!queryString.isEmpty()) {
            target += (target.contains("?") ? "&" : "?") + queryString;
        }
        return target;
    }

    private RawResponse sendWithHeaders(String method, String url, byte[] body,
                                        Map<String, String> customHeaders, String appToken,
                                        String bearerToken) {
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("Accept", "application/json");
        if (body != null) {
            headers.put("Content-Type", "application/json");
        }
        if (appToken != null) {
            headers.put("x-brainid-access-token", appToken);
        }
        if (bearerToken != null) {
            headers.put("Authorization", "Bearer " + bearerToken);
        }
        if (customHeaders != null) {
            for (Map.Entry<String, String> entry : customHeaders.entrySet()) {
                if (entry.getKey() == null) {
                    continue;
                }
                setHeaderCaseInsensitive(headers, entry.getKey(), entry.getValue());
            }
        }
        return send(method, url, body, headers);
    }

    private static void setHeaderCaseInsensitive(Map<String, String> headers, String name, String value) {
        Iterator<Map.Entry<String, String>> iterator = headers.entrySet().iterator();
        while (iterator.hasNext()) {
            if (iterator.next().getKey().equalsIgnoreCase(name)) {
                iterator.remove();
            }
        }
        if (value != null) {
            headers.put(name, value);
        }
    }

    private Object handleGenericResponse(RawResponse response) {
        if (!isSuccessful(response.status)) {
            String[] error = errorCodeAndMessage(response.body);
            throw new OpenApiError(response.status, error[0], error[1], response.body);
        }
        if (response.body.isEmpty()) {
            return "";
        }
        try {
            return Json.parse(response.body);
        } catch (RuntimeException e) {
            return response.body;
        }
    }
}
