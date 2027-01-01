package cn.tolim.brainid.oapi.sdk.model;

import cn.tolim.brainid.oapi.sdk.crypto.Crypto;

/** Pending authorization-code login state bound to the browser login state cookie. */
public final class PendingLogin {
    private final String state;
    private final String nonce;
    private final String codeVerifier;
    private final String redirectAfter;
    private final long createdAt;
    private final long expiresAt;
    private final String requestId;
    private final String stateCookieHash;

    public PendingLogin(String state, String nonce, String codeVerifier, String redirectAfter,
                        long createdAt, long expiresAt) {
        this(state, nonce, codeVerifier, redirectAfter, createdAt, expiresAt, null, null);
    }

    public PendingLogin(String state, String nonce, String codeVerifier, String redirectAfter,
                        long createdAt, long expiresAt, String requestId) {
        this(state, nonce, codeVerifier, redirectAfter, createdAt, expiresAt, requestId, null);
    }

    public PendingLogin(String state, String nonce, String codeVerifier, String redirectAfter,
                        long createdAt, long expiresAt, String requestId, String stateCookieHash) {
        this.state = state;
        this.nonce = nonce;
        this.codeVerifier = codeVerifier;
        this.redirectAfter = redirectAfter;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
        this.requestId = requestId;
        this.stateCookieHash = stateCookieHash;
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

    public String getStateCookieHash() {
        return stateCookieHash;
    }

    /** Hash of the browser state cookie this pending login is bound to. */
    public String expectedStateCookieHash() {
        if (stateCookieHash != null && !stateCookieHash.isEmpty()) {
            return stateCookieHash;
        }
        return Crypto.sha256Hex(state == null ? "" : state);
    }

    public boolean isExpired(long nowSeconds) {
        return nowSeconds >= expiresAt;
    }

    /** Never prints secret verifier material or the state cookie hash. */
    @Override
    public String toString() {
        return "PendingLogin{state='" + state + "', nonce='" + nonce
                + "', codeVerifier='<redacted>', redirectAfter='" + redirectAfter
                + "', createdAt=" + createdAt + ", expiresAt=" + expiresAt
                + ", requestId='" + requestId + "', stateCookieHash='<redacted>'}";
    }
}
