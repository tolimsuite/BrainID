package cn.tolim.brainid.oapi.sdk.model;

/** BrainID Open API application access token with cache expiration. */
public final class AccessToken {
    private final String accessToken;
    private final long expiresIn;
    private final long expiresAtUnix;

    public AccessToken(String accessToken, long expiresIn, long expiresAtUnix) {
        this.accessToken = accessToken;
        this.expiresIn = expiresIn;
        this.expiresAtUnix = expiresAtUnix;
    }

    public String getAccessToken() {
        return accessToken;
    }

    public long getExpiresIn() {
        return expiresIn;
    }

    public long getExpiresAtUnix() {
        return expiresAtUnix;
    }

    /** Never prints the raw token value. */
    @Override
    public String toString() {
        return "AccessToken{accessToken='<redacted>', expiresIn=" + expiresIn
                + ", expiresAtUnix=" + expiresAtUnix + "}";
    }
}
