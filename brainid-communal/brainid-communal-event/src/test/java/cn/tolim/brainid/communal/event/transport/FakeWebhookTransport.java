package cn.tolim.brainid.communal.event.transport;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

public final class FakeWebhookTransport implements WebhookTransport {

    private final List<WebhookTransportRequest> requests = new ArrayList<>();
    private final Deque<Object> outcomes = new ArrayDeque<>();

    public void enqueueResponse(int statusCode) {
        outcomes.add(new WebhookTransportResponse(statusCode));
    }

    public void enqueueFailure(String message) {
        outcomes.add(new WebhookTransportException(message));
    }

    @Override
    public WebhookTransportResponse post(WebhookTransportRequest request) {
        requests.add(request);
        Object outcome = outcomes.isEmpty() ? new WebhookTransportResponse(200) : outcomes.poll();
        if (outcome instanceof WebhookTransportException failure) {
            throw failure;
        }
        return (WebhookTransportResponse) outcome;
    }

    public List<WebhookTransportRequest> requests() {
        return List.copyOf(requests);
    }
}