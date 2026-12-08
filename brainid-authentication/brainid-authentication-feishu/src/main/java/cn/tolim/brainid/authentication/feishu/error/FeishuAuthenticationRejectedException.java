package cn.tolim.brainid.authentication.feishu.error;

import cn.tolim.brainid.communal.core.error.UnauthorizedException;

public final class FeishuAuthenticationRejectedException extends UnauthorizedException {

    public FeishuAuthenticationRejectedException() {
        super(FeishuErrorCodes.FEISHU_AUTHENTICATION_REJECTED,
                "feishu rejected the authorization code or user access token");
    }
}