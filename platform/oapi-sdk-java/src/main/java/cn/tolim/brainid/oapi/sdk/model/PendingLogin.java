package cn.tolim.brainid.oapi.sdk.model;

/** Pending authorization-code login state. */
public final class PendingLogin {
    private final String state;
    private final String nonce;
    private final String codeVerifier;
    private final String redirectAfter;
    private final long createdAt;
    private final long expiresAt;
    private final String requestId;

    public PendingLogin(String state, String nonce, String codeVerifier, String redirectAfter,
                        long createdAt, long expiresAt) {
        this(state, nonce, codeVerifier, redirectAfter, createdAt, expiresAt, null);
    }

    public PendingLogin(String state, String nonce, String codeVerifier, String redirectAfter,
                        long createdAt, long expiresAt, String requestId) {
        this.state = state;
        this.nonce = nonce;
        this.codeVerifier = codeVerifier;
        this.redirectAfter = redirectAfter;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
        this.requestId = requestId;
    }

    public String getState() {
        return state;
    }

    public String getNonce() {
        return nonce;
    }

    public String getCodeVerifier() {
        return codeVerifier;
    }

    public String getRedirectAfter() {
        return redirectAfter;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public long getExpiresAt() {
        return expiresAt;
    }

    public String getRequestId() {
        return requestId;
    }

    public boolean isExpired(long nowSeconds) {
        return nowSeconds >= expiresAt;
    }
}
