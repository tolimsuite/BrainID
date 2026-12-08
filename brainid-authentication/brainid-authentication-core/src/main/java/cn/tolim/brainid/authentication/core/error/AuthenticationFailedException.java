package cn.tolim.brainid.authentication.core.error;

import cn.tolim.brainid.communal.core.error.UnauthorizedException;

public final class AuthenticationFailedException extends UnauthorizedException {

    public AuthenticationFailedException() {
        super(AuthenticationErrorCodes.AUTHENTICATION_FAILED, "authentication failed");
    }
}