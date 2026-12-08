package cn.tolim.brainid.authentication.feishu.error;

import cn.tolim.brainid.communal.core.error.ValidationException;

public final class FeishuAuthorizationStateException extends ValidationException {

    public FeishuAuthorizationStateException() {
        super(FeishuErrorCodes.FEISHU_AUTHORIZATION_STATE_INVALID,
                "feishu authorization state is missing, expired, or does not match");
    }
}