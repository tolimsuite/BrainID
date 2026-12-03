package cn.tolim.brainid.communal.authentication.otp.impl;

import cn.tolim.brainid.communal.authentication.otp.AbstractOtpAuthn;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;

public class CapOtpAuthn extends AbstractOtpAuthn {

    public CapOtpAuthn() {
        otpType = OtpTypes.CAP_OTP;
    }

    @Override
    public boolean produce(UserInfo userInfo) {
        return false;
    }

    @Override
    public boolean validate(UserInfo userInfo, String token) {
        return false;
    }

    @Override
    public boolean validate(String sharedSecret, String token) {
        return false;
    }

}
