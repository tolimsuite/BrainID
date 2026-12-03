package cn.tolim.brainid.communal.authentication.core.jwt;

public class RefreshTokenReuseException extends RuntimeException {

    private final String sessionId;

    public RefreshTokenReuseException(String sessionId) {
        super("Refresh token reuse detected");
        this.sessionId = sessionId;
    }

    public String getSessionId() {
        return sessionId;
    }
}
