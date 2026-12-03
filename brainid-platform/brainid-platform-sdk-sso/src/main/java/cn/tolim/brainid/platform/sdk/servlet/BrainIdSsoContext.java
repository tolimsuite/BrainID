package cn.tolim.brainid.platform.sdk.servlet;

import cn.tolim.brainid.platform.sdk.model.AuthorizationCheckResponse;
import cn.tolim.brainid.platform.sdk.model.AuthorizationDataObligation;
import jakarta.servlet.http.HttpServletRequest;

import java.util.List;

public final class BrainIdSsoContext {

    public static final String SESSION_ATTRIBUTE =
            "cn.tolim.brainid.platform.sdk.sso.session";
    public static final String CHECK_ATTRIBUTE =
            "cn.tolim.brainid.platform.sdk.sso.check";
    public static final String DATA_ATTRIBUTE =
            "cn.tolim.brainid.platform.sdk.sso.data";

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

    public static List<String> permissions(HttpServletRequest request) {
        BrainIdSsoSession session = session(request);
        return session == null ? List.of() : session.permissions();
    }

    public static AuthorizationCheckResponse check(HttpServletRequest request) {
        Object value = request.getAttribute(CHECK_ATTRIBUTE);
        return value instanceof AuthorizationCheckResponse response ? response : null;
    }

    public static AuthorizationDataObligation dataObligation(
            HttpServletRequest request) {
        Object value = request.getAttribute(DATA_ATTRIBUTE);
        return value instanceof AuthorizationDataObligation obligation
                ? obligation
                : null;
    }
}
