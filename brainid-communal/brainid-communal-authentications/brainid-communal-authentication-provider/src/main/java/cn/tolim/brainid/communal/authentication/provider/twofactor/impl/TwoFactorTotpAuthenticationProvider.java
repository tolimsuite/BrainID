package cn.tolim.brainid.communal.authentication.provider.twofactor.impl;

import cn.tolim.brainid.communal.authentication.core.LoginCredential;
import cn.tolim.brainid.communal.authentication.core.realm.AbstractAuthenticationRealm;
import cn.tolim.brainid.communal.authentication.otp.AbstractOtpAuthn;
import cn.tolim.brainid.communal.authentication.provider.AbstractAuthenticationProvider;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

public class TwoFactorTotpAuthenticationProvider extends AbstractAuthenticationProvider {
    private static final Logger logger = LoggerFactory.getLogger(TwoFactorTotpAuthenticationProvider.class);

    public TwoFactorTotpAuthenticationProvider(AbstractAuthenticationRealm authenticationRealm, AbstractOtpAuthn tfaOtpAuthn) {
        this.authenticationRealm = authenticationRealm;
        this.tfaOtpAuthn = tfaOtpAuthn;
    }

    @Override
    public String getProviderName() {
        return "twoFactorTotp" + PROVIDER_SUFFIX;
    }

    @Override
    public Authentication doAuthenticate(LoginCredential credential) {
        throw new UnsupportedOperationException(
                getProviderName() + " requires two-factor authentication");
    }

    @Override
    public Authentication doTwoFactorAuthenticate(LoginCredential credential, UserInfo user) {
        UserInfo userTotp = authenticationRealm.loadUserInfoById(user.getId());
        if (userTotp == null) {
            throw new BadCredentialsException(WebContext.getI18nValue("login.error.username"));
        }
        matches(credential.getOtpCaptcha(), userTotp.getSharedSecret());
        return new UsernamePasswordAuthenticationToken(credential.getUsername(), "TOTP");
    }

    protected void matches(String captcha, String sharedSecret) {
        if (captcha == null || !tfaOtpAuthn.validate(sharedSecret, captcha)) {
            String message = WebContext.getI18nValue("login.error.captcha");
            logger.debug("login captcha valid error.");
            throw new BadCredentialsException(message);
        }
    }

}
