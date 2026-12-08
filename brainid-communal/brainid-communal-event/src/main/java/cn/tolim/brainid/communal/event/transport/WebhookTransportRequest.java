package cn.tolim.brainid.communal.event.transport;

import java.util.Map;

public record WebhookTransportRequest(String url, Map<String, String> headers, byte[] body) {

    public WebhookTransportRequest {
        if (url == null || url.isBlank()) {
            throw new IllegalArgumentException("url must not be blank");
        }
        if (headers == null) {
            throw new IllegalArgumentException("headers must not be null");
        }
        headers = Map.copyOf(headers);
        if (body == null) {
            throw new IllegalArgumentException("body must not be null");
        }
    }
}