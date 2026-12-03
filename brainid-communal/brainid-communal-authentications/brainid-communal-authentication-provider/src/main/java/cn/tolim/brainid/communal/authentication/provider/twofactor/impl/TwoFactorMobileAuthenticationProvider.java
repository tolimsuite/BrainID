package cn.tolim.brainid.communal.authentication.provider.twofactor.impl;

import cn.tolim.brainid.communal.authentication.core.LoginCredential;
import cn.tolim.brainid.communal.authentication.otp.AbstractOtpAuthn;
import cn.tolim.brainid.communal.authentication.otp.sms.SmsOtpAuthnService;
import cn.tolim.brainid.communal.authentication.provider.AbstractAuthenticationProvider;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

public class TwoFactorMobileAuthenticationProvider extends AbstractAuthenticationProvider {
    private static final Logger logger = LoggerFactory.getLogger(TwoFactorMobileAuthenticationProvider.class);

    SmsOtpAuthnService smsOtpAuthnService;

    public TwoFactorMobileAuthenticationProvider(SmsOtpAuthnService smsOtpAuthnService) {
        this.smsOtpAuthnService = smsOtpAuthnService;
    }

    @Override
    public String getProviderName() {
        return "twoFactorMobile" + PROVIDER_SUFFIX;
    }

    @Override
    public Authentication doAuthenticate(LoginCredential credential) {
        throw new UnsupportedOperationException(
                getProviderName() + " requires two-factor authentication");
    }

    @Override
    public Authentication doTwoFactorAuthenticate(LoginCredential credential, UserInfo user) {
        matches(credential.getOtpCaptcha(), user);
        return new UsernamePasswordAuthenticationToken(credential.getUsername(), "mobile");
    }

    protected void matches(String captcha, UserInfo userInfo) {
        UserInfo validUserInfo = new UserInfo();
        validUserInfo.setUsername(userInfo.getUsername());
        validUserInfo.setId(userInfo.getId());
        AbstractOtpAuthn smsOtpAuthn = smsOtpAuthnService.getByInstId(userInfo.getInstId());
        if (captcha == null || !smsOtpAuthn.validate(validUserInfo, captcha)) {
            String message = WebContext.getI18nValue("login.error.captcha");
            logger.debug("login captcha valid error.");
            throw new BadCredentialsException(message);
        }
    }

}
