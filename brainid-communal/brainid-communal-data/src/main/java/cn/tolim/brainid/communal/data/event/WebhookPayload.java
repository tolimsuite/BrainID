package cn.tolim.brainid.communal.data.event;

public final class WebhookPayload {

    private WebhookPayload() {
    }

    public static String body(EventRecord event) {
        StringBuilder out = new StringBuilder();
        out.append("{\"eventId\":").append(JsonText.quote(event.id()));
        out.append(",\"eventType\":").append(JsonText.quote(event.eventType()));
        out.append(",\"aggregate\":").append(JsonText.quote(event.aggregate()));
        out.append(",\"aggregateId\":").append(JsonText.quote(event.aggregateId()));
        out.append(",\"occurredAt\":").append(JsonText.quote(event.occurredDate().toString()));
        out.append(",\"payload\":").append(event.payload() == null ? "null" : event.payload());
        out.append('}');
        return out.toString();
    }
}