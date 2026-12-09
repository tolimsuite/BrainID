package cn.tolim.brainid.mgt.integration.service;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

public final class HttpPlatformIntegrationTester implements PlatformIntegrationTester {

    private static final Duration TIMEOUT = Duration.ofSeconds(5);
    private static final String FEISHU_TOKEN_URL =
            "https://open.feishu.cn/open-apis/auth/v3/tenant_access_token/internal";
    private static final String DINGTALK_TOKEN_URL =
            "https://api.dingtalk.com/v1.0/oauth2/accessToken";

    private final HttpClient http;
    private final JsonMapper mapper;

    public HttpPlatformIntegrationTester(JsonMapper mapper) {
        this.mapper = mapper;
        this.http = HttpClient.newBuilder()
                .connectTimeout(TIMEOUT)
                .build();
    }

    @Override
    public Outcome test(String provider, String appId, String secret) {
        try {
            return switch (provider) {
                case "feishu" -> feishu(appId, secret);
                case "dingtalk" -> dingtalk(appId, secret);
                default -> new Outcome(false, "unsupported provider");
            };
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Outcome(false, "connection interrupted");
        } catch (IOException | JacksonException e) {
            return new Outcome(false, "connection failed");
        } catch (RuntimeException e) {
            return new Outcome(false, "credential check failed");
        }
    }

    private Outcome feishu(String appId, String secret) throws IOException, InterruptedException, JacksonException {
        JsonNode node = post(FEISHU_TOKEN_URL, Map.of("app_id", appId, "app_secret", secret));
        if (node.path("code").asInt(-1) == 0) {
            return new Outcome(true, "ok");
        }
        String message = node.path("msg").asText("");
        return new Outcome(false, message.isBlank()
                ? "Feishu rejected the credentials"
                : "Feishu: " + message);
    }

    private Outcome dingtalk(String appId, String secret) throws IOException, InterruptedException, JacksonException {
        JsonNode node = post(DINGTALK_TOKEN_URL, Map.of("appKey", appId, "appSecret", secret));
        if (!node.path("accessToken").asText("").isBlank()) {
            return new Outcome(true, "ok");
        }
        String message = node.path("message").asText("");
        return new Outcome(false, message.isBlank()
                ? "DingTalk rejected the credentials"
                : "DingTalk: " + message);
    }

    private JsonNode post(String url, Map<String, String> body)
            throws IOException, InterruptedException, JacksonException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(TIMEOUT)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(
                        mapper.writeValueAsString(body), StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            return mapper.createObjectNode()
                    .put("code", -1)
                    .put("message", "HTTP " + response.statusCode());
        }
        return mapper.readTree(response.body());
    }
}