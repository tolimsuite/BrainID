package cn.tolim.brainid.communal.security.contract;

import cn.dev33.satoken.stp.StpUtil;

public final class SecurityContext {

    private SecurityContext() {
    }

    public static String getUserId() {
        return StpUtil.getLoginIdAsString();
    }

    public static boolean hasPermission(String permission) {
        return StpUtil.hasPermission(permission);
    }

    public static void checkPermission(String permission) {
        StpUtil.checkPermission(permission);
    }

    public static String getTokenValue() {
        return StpUtil.getTokenValue();
    }
}
