package cn.tolim.brainid.communal.event.domain;

public record WebhookDispatchReport(int due, int succeeded, int retrying, int failed) {

    public WebhookDispatchReport {
        if (due < 0 || succeeded < 0 || retrying < 0 || failed < 0) {
            throw new IllegalArgumentException("dispatch counts must not be negative");
        }
        if (due != succeeded + retrying + failed) {
            throw new IllegalArgumentException("due must equal succeeded + retrying + failed");
        }
    }
}