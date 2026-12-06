package cn.tolim.brainid.communal.protocol.authorize.access;

import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import jakarta.servlet.http.HttpSession;

public final class ProtectedAppGuard {

    private static final String SESSION_ATTRIBUTE_PREFIX = "brainid.protected-app.";

    private ProtectedAppGuard() {
    }

    public static boolean isProtected(UserInfo user, String appId) {
        if (user == null || appId == null || appId.isBlank()) {
            return false;
        }
        return user.getProtectedAppsMap().containsKey(appId);
    }

    public static boolean isValidated(String appId) {
        if (appId == null || appId.isBlank()) {
            return false;
        }
        HttpSession session = WebContext.getSession(false);
        if (session == null) {
            return false;
        }
        return Boolean.TRUE.equals(session.getAttribute(sessionAttribute(appId)));
    }

    public static void markValidated(String appId) {
        if (appId == null || appId.isBlank()) {
            return;
        }
        WebContext.getSession(true).setAttribute(sessionAttribute(appId), Boolean.TRUE);
    }

    static String sessionAttribute(String appId) {
        return SESSION_ATTRIBUTE_PREFIX + appId;
    }
}