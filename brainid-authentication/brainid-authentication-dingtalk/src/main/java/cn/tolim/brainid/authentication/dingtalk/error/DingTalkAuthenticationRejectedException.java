package cn.tolim.brainid.authentication.dingtalk.error;

import cn.tolim.brainid.communal.core.error.UnauthorizedException;

public final class DingTalkAuthenticationRejectedException extends UnauthorizedException {

    public DingTalkAuthenticationRejectedException() {
        super(DingTalkErrorCodes.DINGTALK_AUTHENTICATION_REJECTED,
                "dingtalk rejected the authorization code or user access token");
    }
}