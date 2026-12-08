package cn.tolim.brainid.core.security.access;

import cn.dev33.satoken.stp.StpUtil;
import cn.tolim.brainid.communal.core.error.ForbiddenException;
import cn.tolim.brainid.core.security.error.SecurityErrorCodes;
import cn.tolim.brainid.core.session.login.LoginSessions;

public final class SecurityAccess {

    private final LoginSessions sessions;

    public SecurityAccess(LoginSessions sessions) {
        this.sessions = sessions;
    }

    public String requireLoginId() {
        return sessions.requireLoginId();
    }

    public boolean isLoggedIn() {
        return sessions.isLoggedIn();
    }

    public boolean hasPermission(String permission) {
        requirePermissionText(permission);
        return StpUtil.hasPermission(permission);
    }

    public void requirePermission(String permission) {
        if (!hasPermission(permission)) {
            throw new ForbiddenException(SecurityErrorCodes.PERMISSION_DENIED, "permission denied");
        }
    }

    public boolean hasRole(String role) {
        requireRoleText(role);
        return StpUtil.hasRole(role);
    }

    public void requireRole(String role) {
        if (!hasRole(role)) {
            throw new ForbiddenException(SecurityErrorCodes.ROLE_DENIED, "role denied");
        }
    }

    private static void requirePermissionText(String permission) {
        if (permission == null || permission.isBlank()) {
            throw new IllegalArgumentException("permission must not be blank");
        }
    }

    private static void requireRoleText(String role) {
        if (role == null || role.isBlank()) {
            throw new IllegalArgumentException("role must not be blank");
        }
    }
}