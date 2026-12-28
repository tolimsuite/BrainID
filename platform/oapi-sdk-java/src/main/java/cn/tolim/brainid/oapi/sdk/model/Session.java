package cn.tolim.brainid.oapi.sdk.model;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Local application session established by the OIDC login callback. */
public final class Session {
    private final String sessionId;
    private final String subject;
    private final String sid;
    private final String idToken;
    private final String accessToken;
    private final String refreshToken;
    private final Map<String, Object> claims;
    private final long createdAt;
    private long lastAccessedAt;
    private final long expiresAt;

    public Session(String sessionId, String subject, String sid, String idToken, String accessToken,
                   String refreshToken, Map<String, Object> claims, long createdAt,
                   long lastAccessedAt, long expiresAt) {
        this.sessionId = sessionId;
        this.subject = subject;
        this.sid = sid;
        this.idToken = idToken;
        this.accessToken = accessToken;
        this.refreshToken = refreshToken;
        this.claims = claims == null
                ? Collections.emptyMap()
                : Collections.unmodifiableMap(new LinkedHashMap<>(claims));
        this.createdAt = createdAt;
        this.lastAccessedAt = lastAccessedAt;
        this.expiresAt = expiresAt;
    }

    public String getSessionId() {
        return sessionId;
    }

    public String getSubject() {
        return subject;
    }

    public String getSid() {
        return sid;
    }

    public String getIdToken() {
        return idToken;
    }

    public String getAccessToken() {
        return accessToken;
    }

    public String getRefreshToken() {
        return refreshToken;
    }

    public Map<String, Object> getClaims() {
        return claims;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public long getLastAccessedAt() {
        return lastAccessedAt;
    }

    public void setLastAccessedAt(long lastAccessedAt) {
        this.lastAccessedAt = lastAccessedAt;
    }

    public long getExpiresAt() {
        return expiresAt;
    }

    public boolean isExpired(long nowSeconds) {
        return nowSeconds >= expiresAt;
    }
}
