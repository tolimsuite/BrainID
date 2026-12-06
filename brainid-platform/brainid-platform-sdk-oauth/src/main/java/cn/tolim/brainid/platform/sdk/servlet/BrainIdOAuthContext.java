package cn.tolim.brainid.platform.sdk.servlet;

import jakarta.servlet.http.HttpServletRequest;

public final class BrainIdOAuthContext {

    public static final String SESSION_ATTRIBUTE =
            "cn.tolim.brainid.platform.sdk.oauth.session";

    static final String LOGIN_STATE_ATTRIBUTE =
            "cn.tolim.brainid.platform.sdk.oauth.login";

    private BrainIdOAuthContext() {
    }

    public static BrainIdOAuthSession session(HttpServletRequest request) {
        Object value = request.getAttribute(SESSION_ATTRIBUTE);
        if (value instanceof BrainIdOAuthSession session) {
            return session;
        }
        Object sessionValue = request.getSession(false) == null
                ? null
                : request.getSession(false).getAttribute(SESSION_ATTRIBUTE);
        return sessionValue instanceof BrainIdOAuthSession session ? session : null;
    }
}