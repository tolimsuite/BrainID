package cn.tolim.brainid.communal.event.transport;

public class WebhookTransportException extends RuntimeException {

    public WebhookTransportException(String message) {
        super(message);
    }

    public WebhookTransportException(String message, Throwable cause) {
        super(message, cause);
    }
}