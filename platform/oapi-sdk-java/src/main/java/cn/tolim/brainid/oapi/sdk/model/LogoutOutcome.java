package cn.tolim.brainid.oapi.sdk.model;

/** Outcome of processing a RabbitMQ logout notification message. */
public final class LogoutOutcome {
    public enum Status {
        OK,
        DUPLICATE,
        TEST_CHALLENGE,
        IGNORED,
        INVALID_MESSAGE,
        INVALID_TOKEN,
        SERVER_ERROR
    }

    private final Status status;
    private final boolean handled;
    private final String ignoredReason;
    private final int deletedSessions;
    private final boolean duplicate;
    private final boolean test;
    private final String proof;
    private final String error;

    private LogoutOutcome(Status status, boolean handled, String ignoredReason, int deletedSessions,
                          boolean duplicate, boolean test, String proof, String error) {
        this.status = status;
        this.handled = handled;
        this.ignoredReason = ignoredReason;
        this.deletedSessions = deletedSessions;
        this.duplicate = duplicate;
        this.test = test;
        this.proof = proof;
        this.error = error;
    }

    public static LogoutOutcome fromTokenOutcome(LogoutTokenOutcome outcome) {
        if (outcome.isTest()) {
            return new LogoutOutcome(Status.TEST_CHALLENGE, true, null, 0, false, true,
                    outcome.getProof(), null);
        }
        if (outcome.isDuplicate()) {
            return new LogoutOutcome(Status.DUPLICATE, true, null, 0, true, false, null, null);
        }
        return new LogoutOutcome(Status.OK, true, null, outcome.getDeletedSessions(), false, false,
                null, null);
    }

    public static LogoutOutcome ignored(String reason) {
        return new LogoutOutcome(Status.IGNORED, false, reason, 0, false, false, null, null);
    }

    public static LogoutOutcome invalidMessage(String reason) {
        return new LogoutOutcome(Status.INVALID_MESSAGE, false, null, 0, false, false, null, reason);
    }

    public static LogoutOutcome invalidToken(String reason) {
        return new LogoutOutcome(Status.INVALID_TOKEN, false, null, 0, false, false, null, reason);
    }

    public static LogoutOutcome serverError(String reason) {
        return new LogoutOutcome(Status.SERVER_ERROR, false, null, 0, false, false, null, reason);
    }

    public Status getStatus() {
        return status;
    }

    public boolean isHandled() {
        return handled;
    }

    public String getIgnoredReason() {
        return ignoredReason;
    }

    public int getDeletedSessions() {
        return deletedSessions;
    }

    public boolean isDuplicate() {
        return duplicate;
    }

    public boolean isTest() {
        return test;
    }

    public String getProof() {
        return proof;
    }

    public String getError() {
        return error;
    }

    /** Whether the RabbitMQ consumer should ack (true) or nack/requeue (false). */
    public boolean shouldAck() {
        return status != Status.SERVER_ERROR;
    }
}
