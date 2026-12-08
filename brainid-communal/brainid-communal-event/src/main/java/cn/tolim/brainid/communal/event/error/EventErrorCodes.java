package cn.tolim.brainid.communal.event.error;

public final class EventErrorCodes {

    public static final String WEBHOOK_SUBSCRIPTION_NOT_FOUND = "WEBHOOK_SUBSCRIPTION_NOT_FOUND";
    public static final String WEBHOOK_URL_INVALID = "WEBHOOK_URL_INVALID";
    public static final String WEBHOOK_EVENT_TYPES_INVALID = "WEBHOOK_EVENT_TYPES_INVALID";
    public static final String EVENT_PAYLOAD_TOO_LARGE = "EVENT_PAYLOAD_TOO_LARGE";

    private EventErrorCodes() {
    }
}