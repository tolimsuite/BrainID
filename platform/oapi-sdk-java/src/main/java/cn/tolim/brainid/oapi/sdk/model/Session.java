package cn.tolim.brainid.oapi.sdk.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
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

    /**
     * Subjects a logout token {@code sub} may match for this session: the session subject plus
     * identity aliases from protocol claims ({@code sub}, {@code userId}, {@code username}).
     */
    public List<String> subjectAliases() {
        List<String> keys = new ArrayList<>();
        if (subject != null && !subject.isEmpty()) {
            keys.add(subject);
        }
        for (String name : List.of("sub", "userId", "username")) {
            String value = claims.get(name) instanceof String text ? text.trim() : null;
            if (value != null && !value.isEmpty() && !keys.contains(value)) {
                keys.add(value);
            }
        }
        return keys;
    }

    /** Never prints token material. */
    @Override
    public String toString() {
        return "Session{sessionId='" + sessionId + "', subject='" + subject
                + "', sid='" + sid + "', idToken='<redacted>', accessToken='<redacted>'"
                + ", refreshToken='" + (refreshToken == null ? "null" : "<redacted>") + "'"
                + ", claims=" + claims + ", createdAt=" + createdAt
                + ", lastAccessedAt=" + lastAccessedAt + ", expiresAt=" + expiresAt + "}";
    }
}
