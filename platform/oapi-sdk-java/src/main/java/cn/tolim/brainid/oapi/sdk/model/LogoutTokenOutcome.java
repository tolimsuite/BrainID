package cn.tolim.brainid.oapi.sdk.model;

/** Outcome of validating and applying a logout+jwt token. */
public final class LogoutTokenOutcome {
    public enum Kind {
        OK,
        DUPLICATE,
        TEST_CHALLENGE
    }

    private final Kind kind;
    private final int deletedSessions;
    private final String proof;

    private LogoutTokenOutcome(Kind kind, int deletedSessions, String proof) {
        this.kind = kind;
        this.deletedSessions = deletedSessions;
        this.proof = proof;
    }

    public static LogoutTokenOutcome ok(int deletedSessions) {
        return new LogoutTokenOutcome(Kind.OK, deletedSessions, null);
    }

    public static LogoutTokenOutcome duplicate() {
        return new LogoutTokenOutcome(Kind.DUPLICATE, 0, null);
    }

    public static LogoutTokenOutcome testChallenge(String proof) {
        return new LogoutTokenOutcome(Kind.TEST_CHALLENGE, 0, proof);
    }

    public Kind getKind() {
        return kind;
    }

    public int getDeletedSessions() {
        return deletedSessions;
    }

    public String getProof() {
        return proof;
    }

    public boolean isOk() {
        return kind == Kind.OK;
    }

    public boolean isDuplicate() {
        return kind == Kind.DUPLICATE;
    }

    public boolean isTest() {
        return kind == Kind.TEST_CHALLENGE;
    }

    public boolean isTestChallenge() {
        return kind == Kind.TEST_CHALLENGE;
    }
}
