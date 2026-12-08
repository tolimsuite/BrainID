package cn.tolim.brainid.communal.event.transport;

public interface WebhookTransport {

    WebhookTransportResponse post(WebhookTransportRequest request);
}