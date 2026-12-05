package cn.tolim.brainid.communal.authentication.provider.twofactor.impl;

import cn.tolim.brainid.communal.authentication.core.LoginCredential;
import cn.tolim.brainid.communal.authentication.core.realm.AbstractAuthenticationRealm;
import cn.tolim.brainid.communal.authentication.otp.impl.HotpOtpAuthn;
import cn.tolim.brainid.communal.authentication.provider.AbstractAuthenticationProvider;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

public class TwoFactorHotpAuthenticationProvider extends AbstractAuthenticationProvider {
    private static final Logger logger =
            LoggerFactory.getLogger(TwoFactorHotpAuthenticationProvider.class);
    private static final String INVALID_CODE_MESSAGE = "The verification code is invalid";

    private final HotpOtpAuthn hotpOtpAuthn;
    private final UserInfoService userInfoService;

    public TwoFactorHotpAuthenticationProvider(AbstractAuthenticationRealm authenticationRealm,
                                               HotpOtpAuthn hotpOtpAuthn,
                                               UserInfoService userInfoService) {
        this.authenticationRealm = authenticationRealm;
        this.hotpOtpAuthn = hotpOtpAuthn;
        this.userInfoService = userInfoService;
    }

    @Override
    public String getProviderName() {
        return "twoFactorHotp" + PROVIDER_SUFFIX;
    }

    @Override
    public Authentication doAuthenticate(LoginCredential credential) {
        throw new UnsupportedOperationException(
                getProviderName() + " requires two-factor authentication");
    }

    @Override
    public Authentication doTwoFactorAuthenticate(LoginCredential credential, UserInfo user) {
        UserInfo hotpUser = authenticationRealm.loadUserInfoById(user.getId());
        if (hotpUser == null
                || StringUtils.isBlank(hotpUser.getSharedSecret())
                || StringUtils.isBlank(hotpUser.getSharedCounter())) {
            logger.debug("HOTP login rejected because the credential is not provisioned.");
            throw new BadCredentialsException(INVALID_CODE_MESSAGE);
        }
        if (!hotpOtpAuthn.validate(hotpUser, credential.getOtpCaptcha())) {
            logger.debug("login captcha valid error.");
            throw new BadCredentialsException(INVALID_CODE_MESSAGE);
        }
        // The compare-and-set advance rejects a replayed counter value without a lost update.
        if (!userInfoService.advanceSharedCounter(hotpUser)) {
            logger.debug("HOTP counter advance rejected a replayed code.");
            throw new BadCredentialsException(INVALID_CODE_MESSAGE);
        }
        return new UsernamePasswordAuthenticationToken(credential.getUsername(), "hotp");
    }
}