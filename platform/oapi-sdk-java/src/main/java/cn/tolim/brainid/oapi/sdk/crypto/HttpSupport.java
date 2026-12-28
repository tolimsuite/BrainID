package cn.tolim.brainid.oapi.sdk.crypto;


import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;

/** Thin wrapper around java.net.http.HttpClient used by the core SDK. */
public final class HttpSupport {
    public static final class TransportException extends RuntimeException {
        TransportException(String message) {
            super(message);
        }
    }

    public static final class Result {
        private final int status;
        private final byte[] body;
        private final Map<String, java.util.List<String>> headers;

        Result(int status, byte[] body, Map<String, java.util.List<String>> headers) {
            this.status = status;
            this.body = body == null ? new byte[0] : body;
            this.headers = headers;
        }

        public int status() {
            return status;
        }

        public byte[] body() {
            return body;
        }

        public String text() {
            return new String(body, StandardCharsets.UTF_8);
        }

        public boolean isSuccessful() {
            return status >= 200 && status < 300;
        }

        public Map<String, java.util.List<String>> headers() {
            return headers;
        }
    }

    private final HttpClient client;
    private final Duration timeout;

    public HttpSupport(int timeoutSeconds) {
        int seconds = Math.max(1, timeoutSeconds);
        this.timeout = Duration.ofSeconds(seconds);
        this.client = HttpClient.newBuilder()
                .connectTimeout(timeout)
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
    }

    public Result get(String url, Map<String, String> headers) {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(timeout)
                .GET();
        applyHeaders(builder, headers);
        return send(builder.build());
    }

    public Result post(String url, byte[] body, Map<String, String> headers) {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(timeout)
                .POST(HttpRequest.BodyPublishers.ofByteArray(body == null ? new byte[0] : body));
        applyHeaders(builder, headers);
        return send(builder.build());
    }

    private void applyHeaders(HttpRequest.Builder builder, Map<String, String> headers) {
        if (headers != null) {
            for (Map.Entry<String, String> entry : headers.entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null) {
                    builder.setHeader(entry.getKey(), entry.getValue());
                }
            }
        }
    }

    private Result send(HttpRequest request) {
        try {
            HttpResponse<byte[]> response = client.send(request, HttpResponse.BodyHandlers.ofByteArray());
            return new Result(response.statusCode(), response.body(), response.headers().map());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new TransportException("http request interrupted");
        } catch (IOException | IllegalArgumentException e) {
            throw new TransportException("http request failed: " + e.getClass().getSimpleName());
        }
    }
}
