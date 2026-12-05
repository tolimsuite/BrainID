package cn.tolim.brainid.platform.sdk.servlet;

import jakarta.servlet.http.HttpServletRequest;

public final class BrainIdSsoContext {

    public static final String SESSION_ATTRIBUTE =
            "cn.tolim.brainid.platform.sdk.sso.session";

    static final String LOGIN_STATE_ATTRIBUTE =
            "cn.tolim.brainid.platform.sdk.sso.login";

    private BrainIdSsoContext() {
    }

    public static BrainIdSsoSession session(HttpServletRequest request) {
        Object value = request.getAttribute(SESSION_ATTRIBUTE);
        if (value instanceof BrainIdSsoSession session) {
            return session;
        }
        Object sessionValue = request.getSession(false) == null
                ? null
                : request.getSession(false).getAttribute(SESSION_ATTRIBUTE);
        return sessionValue instanceof BrainIdSsoSession session ? session : null;
    }
}