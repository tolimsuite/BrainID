package cn.tolim.brainid.notify.core.model;

public record RetryReport(int due, int sent, int retrying, int failed) {

    public RetryReport {
        if (due < 0 || sent < 0 || retrying < 0 || failed < 0) {
            throw new IllegalArgumentException("retry counts must not be negative");
        }
        if (due != sent + retrying + failed) {
            throw new IllegalArgumentException("due must equal sent + retrying + failed");
        }
    }
}