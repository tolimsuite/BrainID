package cn.tolim.brainid.communal.authentication.otp.token;

import cn.tolim.brainid.communal.data.idm.entity.UserInfo;

public abstract class AbstractOtpTokenStore {

    public abstract void store(UserInfo userInfo, String token, String receiver, String type);

    public abstract boolean validate(UserInfo userInfo, String token, String type, int interval);
}
