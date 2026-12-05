package cn.tolim.brainid.communal.authentication.otp.impl;

import cn.tolim.brainid.communal.authentication.otp.AbstractOtpAuthn;
import cn.tolim.brainid.communal.authentication.otp.algorithm.HOTP;
import cn.tolim.brainid.communal.crypto.codec.Base32Utils;
import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;

import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;

public class HotpOtpAuthn extends AbstractOtpAuthn {
    boolean addChecksum;
    int truncation = -1;

    public HotpOtpAuthn() {
        otpType = OtpTypes.HOTP_OTP;
    }

    @Override
    public boolean produce(UserInfo userInfo) {
        return true;
    }

    @Override
    public boolean validate(UserInfo userInfo, String token) {
        String sharedSecret = PasswordReciprocal.getInstance().decoder(userInfo.getSharedSecret());
        byte[] byteSharedSecret = Base32Utils.decode(sharedSecret);
        try {
            String hotpToken = HOTP.generateOTP(
                    byteSharedSecret,
                    Long.parseLong(userInfo.getSharedCounter()),
                    digits,
                    addChecksum, truncation
            );
            if (token.equalsIgnoreCase(hotpToken)) {
                return true;
            }
        } catch (InvalidKeyException | NoSuchAlgorithmException e) {
            throw new IllegalStateException(
                    "Unable to generate HOTP for user " + userInfo.getId(), e);
        }
        return false;
    }

    public boolean isAddChecksum() {
        return addChecksum;
    }

    public void setAddChecksum(boolean addChecksum) {
        this.addChecksum = addChecksum;
    }

    public int getTruncation() {
        return truncation;
    }

    public void setTruncation(int truncation) {
        this.truncation = truncation;
    }

    @Override
    public boolean validate(String sharedSecret, String token) {
        return false;
    }

}
