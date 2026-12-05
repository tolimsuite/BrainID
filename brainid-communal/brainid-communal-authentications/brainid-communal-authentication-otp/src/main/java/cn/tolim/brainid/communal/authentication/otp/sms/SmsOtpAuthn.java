package cn.tolim.brainid.communal.authentication.otp.sms;

import cn.tolim.brainid.communal.authentication.otp.AbstractOtpAuthn;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.notification.NotificationDeliveryException;
import org.springframework.core.env.StandardEnvironment;

import java.io.IOException;

public abstract class SmsOtpAuthn extends AbstractOtpAuthn {
    protected StandardEnvironment properties;

    @Override
    public boolean produce(UserInfo userInfo) {
        this.genToken(userInfo);
        return true;
    }

    // Providers that can deliver a caller-supplied code override this; the default refuses.
    public boolean sendCode(UserInfo userInfo, String token) {
        return false;
    }

    // Providers that can deliver arbitrary content override this; the rest report unavailability.
    public void sendNotification(UserInfo userInfo, String content,
                                 SmsNotificationTemplate template) {
        throw new NotificationDeliveryException("SMS_PROVIDER_UNAVAILABLE",
                "The configured SMS provider cannot deliver notification content");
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
