package cn.tolim.brainid.authentication.dingtalk.error;

import cn.tolim.brainid.communal.core.error.UnauthorizedException;

public final class DingTalkIdentityMissingException extends UnauthorizedException {

    public DingTalkIdentityMissingException() {
        super(DingTalkErrorCodes.DINGTALK_IDENTITY_MISSING,
                "dingtalk user response did not contain a user identifier");
    }
}