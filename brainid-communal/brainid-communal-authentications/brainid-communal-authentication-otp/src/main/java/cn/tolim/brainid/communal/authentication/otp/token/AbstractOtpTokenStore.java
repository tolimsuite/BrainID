package cn.tolim.brainid.communal.authentication.otp.token;

import cn.tolim.brainid.communal.authentication.otp.AbstractOtpAuthn;
import cn.tolim.brainid.communal.authentication.otp.OneTimePassword;
import cn.tolim.brainid.communal.crypto.CryptoFacade;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.joda.time.DateTime;
import org.joda.time.Duration;
import org.joda.time.format.DateTimeFormat;

import java.util.List;

public abstract class AbstractOtpTokenStore {

    protected static final int MAX_ATTEMPTS = 5;
    protected static final int ATTEMPT_WINDOW_SECONDS = 300;

    protected static final List<String> KNOWN_TYPES = List.of(
            AbstractOtpAuthn.OtpTypes.MOBILE,
            AbstractOtpAuthn.OtpTypes.SMS,
            AbstractOtpAuthn.OtpTypes.EMAIL,
            AbstractOtpAuthn.OtpTypes.TIMEBASED_OTP,
            AbstractOtpAuthn.OtpTypes.HOTP_OTP,
            AbstractOtpAuthn.OtpTypes.RSA_OTP,
            AbstractOtpAuthn.OtpTypes.CAP_OTP);

    public abstract void store(UserInfo userInfo, String token, String receiver, String type);

    public abstract boolean validate(UserInfo userInfo, String token, String type, int interval);

    public abstract void invalidateAll(UserInfo userInfo);

    protected OneTimePassword createOtp(UserInfo userInfo, String token, String receiver,
                                        String type) {
        OneTimePassword otp = new OneTimePassword();
        otp.setId(userInfo.getUsername() + "_" + type + "_" + token);
        otp.setType(type);
        otp.setUsername(userInfo.getUsername());
        otp.setToken(token);
        otp.setReceiver(receiver);
        otp.setCreateTime(new DateTime().toString("yyyy-MM-dd HH:mm:ss"));
        return otp;
    }

    protected String codeKey(UserInfo userInfo, String type) {
        return userInfo.getUsername() + "_" + type;
    }

    protected boolean matches(String expected, String token) {
        return expected != null && token != null && !token.isBlank()
                && CryptoFacade.constantTimeEquals(expected, token);
    }

    protected boolean isFresh(OneTimePassword otp, int interval) {
        if (otp == null || otp.getCreateTime() == null) {
            return false;
        }
        DateTime created = DateTime.parse(otp.getCreateTime(),
                DateTimeFormat.forPattern("yyyy-MM-dd HH:mm:ss"));
        return new Duration(created, new DateTime()).getStandardSeconds() <= interval;
    }
}
