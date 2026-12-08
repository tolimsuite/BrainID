package cn.tolim.brainid.core.security.error;

import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.exception.NotPermissionException;
import cn.dev33.satoken.exception.NotRoleException;
import cn.dev33.satoken.exception.SaTokenException;
import cn.tolim.brainid.communal.core.error.ForbiddenException;
import cn.tolim.brainid.communal.core.error.UnauthorizedException;
import cn.tolim.brainid.core.session.error.SessionErrorCodes;

public final class SaTokenExceptionTranslator {

    private SaTokenExceptionTranslator() {
    }

    public static RuntimeException translate(SaTokenException exception) {
        return switch (exception) {
            case NotLoginException e -> new UnauthorizedException(
                    SessionErrorCodes.LOGIN_REQUIRED, "login required", e);
            case NotPermissionException e -> new ForbiddenException(
                    SecurityErrorCodes.PERMISSION_DENIED, "permission denied", e);
            case NotRoleException e -> new ForbiddenException(
                    SecurityErrorCodes.ROLE_DENIED, "role denied", e);
            default -> exception;
        };
    }
}