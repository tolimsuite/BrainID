package cn.tolim.brainid.communal.authentication.provider.twofactor.impl;

import cn.tolim.brainid.communal.authentication.core.LoginCredential;
import cn.tolim.brainid.communal.authentication.core.realm.AbstractAuthenticationRealm;
import cn.tolim.brainid.communal.authentication.otp.AbstractOtpAuthn;
import cn.tolim.brainid.communal.authentication.provider.AbstractAuthenticationProvider;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

// The RSA and CAP OTP implementations reject every token, so these types fail closed.
public class TwoFactorTokenCardAuthenticationProvider extends AbstractAuthenticationProvider {
    private static final Logger logger =
            LoggerFactory.getLogger(TwoFactorTokenCardAuthenticationProvider.class);
    private static final String INVALID_CODE_MESSAGE = "The verification code is invalid";

    private final AbstractOtpAuthn tokenCardOtpAuthn;

    public TwoFactorTokenCardAuthenticationProvider(AbstractAuthenticationRealm authenticationRealm,
                                                    AbstractOtpAuthn tokenCardOtpAuthn) {
        this.authenticationRealm = authenticationRealm;
        this.tokenCardOtpAuthn = tokenCardOtpAuthn;
    }

    @Override
    public String getProviderName() {
        return "twoFactor" + tokenCardOtpAuthn.getOtpType() + PROVIDER_SUFFIX;
    }

    @Override
    public Authentication doAuthenticate(LoginCredential credential) {
        throw new UnsupportedOperationException(
                getProviderName() + " requires two-factor authentication");
    }

    @Override
    public Authentication doTwoFactorAuthenticate(LoginCredential credential, UserInfo user) {
        UserInfo tokenUser = authenticationRealm.loadUserInfoById(user.getId());
        if (tokenUser == null || StringUtils.isBlank(tokenUser.getSharedSecret())) {
            logger.debug("Token-card login rejected because no secret is provisioned.");
            throw new BadCredentialsException(INVALID_CODE_MESSAGE);
        }
        if (!tokenCardOtpAuthn.validate(tokenUser, credential.getOtpCaptcha())) {
            logger.debug("login captcha valid error.");
            throw new BadCredentialsException(INVALID_CODE_MESSAGE);
        }
        return new UsernamePasswordAuthenticationToken(credential.getUsername(), "tokenCard");
    }
}