package cn.tolim.brainid.communal.authentication.otp.sms;

import cn.tolim.brainid.communal.authentication.otp.AbstractOtpAuthn;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.springframework.core.env.StandardEnvironment;

import java.io.IOException;

public abstract class SmsOtpAuthn extends AbstractOtpAuthn {
    protected StandardEnvironment properties;

    @Override
    public boolean produce(UserInfo userInfo) {
        this.genToken(userInfo);
        return true;
    }

    @Override
    public boolean validate(UserInfo userInfo, String token) {
        return true;
    }

    public void setProperties(StandardEnvironment properties) {
        this.properties = properties;
    }

    protected void loadProperties() throws IOException {

    }

    @Override
    public void initPropertys() {

    }

    @Override
    public boolean validate(String sharedSecret, String token) {
        return false;
    }

}
