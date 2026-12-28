package cn.tolim.brainid.oapi.sdk.model;

/** Result of a successful OIDC callback: the local session and post-login redirect. */
public final class AuthResult {
    private final Session session;
    private final String redirectAfter;

    public AuthResult(Session session, String redirectAfter) {
        this.session = session;
        this.redirectAfter = redirectAfter;
    }

    public Session getSession() {
        return session;
    }

    public String getRedirectAfter() {
        return redirectAfter;
    }
}
