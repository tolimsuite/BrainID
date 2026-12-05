package cn.tolim.brainid.communal.data.event;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

public class WebhookSender {

    private static final Duration TIMEOUT = Duration.ofSeconds(5);

    private final HttpClient client;

    public record Result(boolean delivered, int statusCode, String error) {
    }

    public WebhookSender() {
        this.client = HttpClient.newBuilder().connectTimeout(TIMEOUT).build();
    }

    public Result post(URI url, String eventType, String body, String signature) {
        HttpRequest request = HttpRequest.newBuilder(url)
                .timeout(TIMEOUT)
                .header("Content-Type", "application/json")
                .header("X-BrainID-Event", eventType)
                .header("X-BrainID-Signature", signature)
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build();
        try {
            HttpResponse<String> response =
                    client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() / 100 == 2) {
                return new Result(true, response.statusCode(), null);
            }
            return new Result(false, response.statusCode(), "HTTP " + response.statusCode());
        } catch (IOException exception) {
            return new Result(false, 0, "connection failed");
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            return new Result(false, 0, "interrupted");
        }
    }
}