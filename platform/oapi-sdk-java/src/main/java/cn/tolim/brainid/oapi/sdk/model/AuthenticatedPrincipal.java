package cn.tolim.brainid.oapi.sdk.model;

import java.util.Map;

/** Authenticated identity extracted from a local session cookie or Bearer token. */
public final class AuthenticatedPrincipal {
    private final String subject;
    private final String sid;
    private final String sessionId;
    private final Session session;
    private final Map<String, Object> claims;
    private final String authType;

    public AuthenticatedPrincipal(String subject, String sid, String sessionId, Session session,
                                  Map<String, Object> claims, String authType) {
        this.subject = subject;
        this.sid = sid;
        this.sessionId = sessionId;
        this.session = session;
        this.claims = claims;
        this.authType = authType;
    }

    public String getSubject() {
        return subject;
    }

    public String getSid() {
        return sid;
    }

    public String getSessionId() {
        return sessionId;
    }

    public Session getSession() {
        return session;
    }

    public Map<String, Object> getClaims() {
        return claims;
    }

    public String getAuthType() {
        return authType;
    }
}
