package cn.tolim.brainid.authentication.dingtalk.error;

import cn.tolim.brainid.communal.core.error.ValidationException;

public final class DingTalkAuthorizationStateException extends ValidationException {

    public DingTalkAuthorizationStateException() {
        super(DingTalkErrorCodes.DINGTALK_AUTHORIZATION_STATE_INVALID,
                "dingtalk authorization state is missing, expired, or does not match");
    }
}