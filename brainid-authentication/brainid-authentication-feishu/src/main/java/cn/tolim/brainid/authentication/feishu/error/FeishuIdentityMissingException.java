package cn.tolim.brainid.authentication.feishu.error;

import cn.tolim.brainid.communal.core.error.UnauthorizedException;

public final class FeishuIdentityMissingException extends UnauthorizedException {

    public FeishuIdentityMissingException() {
        super(FeishuErrorCodes.FEISHU_IDENTITY_MISSING,
                "feishu user response did not contain a user identifier");
    }
}