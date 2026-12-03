package cn.tolim.brainid.communal.authentication.otp.impl;

import cn.tolim.brainid.communal.authentication.otp.AbstractOtpAuthn;
import cn.tolim.brainid.communal.authentication.otp.algorithm.TimeBasedOTP;
import cn.tolim.brainid.communal.crypto.codec.Base32Utils;
import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.apache.commons.codec.binary.Hex;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.TimeZone;

public class TimeBasedOtpAuthn extends AbstractOtpAuthn {
    private static final Logger _logger = LoggerFactory.getLogger(TimeBasedOtpAuthn.class);
    DateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");

    public TimeBasedOtpAuthn() {
        dateFormat.setTimeZone(TimeZone.getTimeZone("UTC"));
    }

    public TimeBasedOtpAuthn(int digits, int interval) {
        dateFormat.setTimeZone(TimeZone.getTimeZone("UTC"));
        super.digits = digits;
        super.interval = interval;
    }

    @Override
    public boolean produce(UserInfo userInfo) {
        return true;
    }

    @Override
    public boolean validate(UserInfo userInfo, String token) {
        return validate(userInfo.getSharedSecret(), token);
    }

    @Override
    public boolean validate(String secret, String token) {
        _logger.debug("utcTime : {}", dateFormat.format(new Date()));
        long currentTimeSeconds = System.currentTimeMillis() / 1000;
        String sharedSecret = PasswordReciprocal.getInstance().decoder(secret);
        byte[] byteSharedSecret = Base32Utils.decode(sharedSecret);
        String hexSharedSecret = Hex.encodeHexString(byteSharedSecret);
        String timeBasedToken = "";
        if ("HmacSHA1".equalsIgnoreCase(crypto)) {
            timeBasedToken = TimeBasedOTP.genOTP(
                    hexSharedSecret,
                    Long.toHexString(currentTimeSeconds / interval).toUpperCase() + "",
                    digits + "");
        } else if ("HmacSHA256".equalsIgnoreCase(crypto)) {
            timeBasedToken = TimeBasedOTP.genOTPHmacSHA256(
                    hexSharedSecret,
                    Long.toHexString(currentTimeSeconds / interval).toUpperCase() + "",
                    digits + "");
        } else if ("HmacSHA512".equalsIgnoreCase(crypto)) {
            timeBasedToken = TimeBasedOTP.genOTPHmacSHA512(
                    hexSharedSecret,
                    Long.toHexString(currentTimeSeconds / interval).toUpperCase() + "",
                    digits + "");
        }
        if (token.equalsIgnoreCase(timeBasedToken)) {
            return true;
        }
        return false;
    }

}
