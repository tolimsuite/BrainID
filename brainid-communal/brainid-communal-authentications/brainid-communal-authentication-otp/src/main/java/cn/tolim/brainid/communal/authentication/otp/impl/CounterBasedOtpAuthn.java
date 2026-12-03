package cn.tolim.brainid.communal.authentication.otp.impl;

import cn.tolim.brainid.communal.authentication.otp.AbstractOtpAuthn;
import cn.tolim.brainid.communal.authentication.otp.algorithm.TimeBasedOTP;
import cn.tolim.brainid.communal.crypto.codec.Base32Utils;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.apache.commons.codec.binary.Hex;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class CounterBasedOtpAuthn extends AbstractOtpAuthn {
    private static final Logger _logger = LoggerFactory.getLogger(CounterBasedOtpAuthn.class);

    public CounterBasedOtpAuthn() {
        otpType = OtpTypes.HOTP_OTP;
    }

    @Override
    public boolean produce(UserInfo userInfo) {
        return true;
    }

    @Override
    public boolean validate(UserInfo userInfo, String token) {
        _logger.debug("SharedCounter : " + userInfo.getSharedCounter());
        byte[] byteSharedSecret = Base32Utils.decode(userInfo.getSharedSecret());
        String hexSharedSecret = Hex.encodeHexString(byteSharedSecret);
        String counterBasedToken = "";
        if ("HmacSHA1".equalsIgnoreCase(crypto)) {
            counterBasedToken = TimeBasedOTP.genOTP(
                    hexSharedSecret,
                    userInfo.getSharedCounter(),
                    "" + digits
            );
        } else if ("HmacSHA256".equalsIgnoreCase(crypto)) {
            counterBasedToken = TimeBasedOTP.genOTPHmacSHA256(
                    hexSharedSecret,
                    userInfo.getSharedCounter(),
                    "" + digits
            );
        } else if ("HmacSHA512".equalsIgnoreCase(crypto)) {
            counterBasedToken = TimeBasedOTP.genOTPHmacSHA512(
                    hexSharedSecret,
                    userInfo.getSharedCounter(),
                    "" + digits
            );
        }

        if (token.equalsIgnoreCase(counterBasedToken)) {
            return true;
        }
        return false;
    }

    @Override
    public boolean validate(String sharedSecret, String token) {
        return false;
    }

}
