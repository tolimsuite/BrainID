package cn.tolim.brainid.communal.event.transport;

public record WebhookTransportResponse(int statusCode) {

    public WebhookTransportResponse {
        if (statusCode < 100 || statusCode > 599) {
            throw new IllegalArgumentException("statusCode must be a valid HTTP status: " + statusCode);
        }
    }

    public boolean successful() {
        return statusCode >= 200 && statusCode < 300;
    }
}