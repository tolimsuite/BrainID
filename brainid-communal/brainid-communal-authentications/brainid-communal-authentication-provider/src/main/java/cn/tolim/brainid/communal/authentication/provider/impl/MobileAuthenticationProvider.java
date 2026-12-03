package cn.tolim.brainid.communal.authentication.provider.impl;

import cn.tolim.brainid.communal.authentication.core.LoginCredential;
import cn.tolim.brainid.communal.authentication.core.realm.AbstractAuthenticationRealm;
import cn.tolim.brainid.communal.authentication.core.session.SessionManager;
import cn.tolim.brainid.communal.authentication.otp.AbstractOtpAuthn;
import cn.tolim.brainid.communal.authentication.otp.sms.SmsOtpAuthnService;
import cn.tolim.brainid.communal.authentication.provider.AbstractAuthenticationProvider;
import cn.tolim.brainid.communal.core.config.ApplicationConfig;
import cn.tolim.brainid.communal.core.constant.auth.ConstsLoginType;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;

public class MobileAuthenticationProvider extends AbstractAuthenticationProvider {

    private static final Logger _logger = LoggerFactory.getLogger(MobileAuthenticationProvider.class);

    SmsOtpAuthnService smsOtpAuthnService;

    public MobileAuthenticationProvider() {
        super();
    }

    public MobileAuthenticationProvider(
            AbstractAuthenticationRealm authenticationRealm,
            ApplicationConfig applicationConfig,
            SmsOtpAuthnService smsOtpAuthnService,
            SessionManager sessionManager) {
        this.authenticationRealm = authenticationRealm;
        this.applicationConfig = applicationConfig;
        this.smsOtpAuthnService = smsOtpAuthnService;
        this.sessionManager = sessionManager;
    }

    @Override
    public String getProviderName() {
        return "mobile" + PROVIDER_SUFFIX;
    }

    @Override
    public Authentication doAuthenticate(LoginCredential loginCredential) {
        UsernamePasswordAuthenticationToken authenticationToken = null;
        _logger.debug("Trying to authenticate user '{}' via {}",
                loginCredential.getPrincipal(), getProviderName());
        try {

            loginCredential.setUsername(loginCredential.getMobile());
            loginCredential.setPassword(loginCredential.getOtpCaptcha());

            _logger.debug("authentication " + loginCredential);

            emptyPasswordValid(loginCredential.getPassword());

            emptyUsernameValid(loginCredential.getUsername());

            UserInfo userInfo = loadUserInfo(loginCredential.getUsername(), loginCredential.getPassword());

            isUserExist(loginCredential, userInfo);

            statusValid(loginCredential, userInfo);

            mobileCaptchaValid(loginCredential.getPassword(), userInfo);

            authenticationRealm.getLoginService().applyPasswordPolicy(userInfo);

            authenticationToken = createOnlineTicket(loginCredential, userInfo);
            _logger.debug("'{}' authenticated successfully by {}.",
                    loginCredential.getPrincipal(), getProviderName());

            authenticationRealm.insertLoginHistory(userInfo,
                    ConstsLoginType.LOCAL,
                    "",
                    "xe00000004",
                    WebConstants.LOGIN_RESULT.SUCCESS);
        } catch (AuthenticationException e) {
            _logger.error("Failed to authenticate user {} via {}: {}",
                    new Object[]{loginCredential.getPrincipal(),
                            getProviderName(),
                            e.getMessage()});
            WebContext.setAttribute(
                    WebConstants.LOGIN_ERROR_SESSION_MESSAGE, e.getMessage());
        } catch (Exception e) {
            _logger.error("Login error Unexpected exception in {} authentication:\n{}",
                    getProviderName(), e.getMessage());
        }

        return authenticationToken;
    }

    protected void mobileCaptchaValid(String password, UserInfo userInfo) {
        if (applicationConfig.getLoginConfig().isMfa()) {
            UserInfo validUserInfo = new UserInfo();
            validUserInfo.setUsername(userInfo.getUsername());
            validUserInfo.setId(userInfo.getId());
            AbstractOtpAuthn smsOtpAuthn = smsOtpAuthnService.getByInstId(userInfo.getInstId());
            if (password == null || !smsOtpAuthn.validate(validUserInfo, password)) {
                String message = WebContext.getI18nValue("login.error.captcha");
                _logger.debug("login captcha valid error.");
                throw new BadCredentialsException(message);
            }
        } else {
            String message = WebContext.getI18nValue("login.mfa.enabled.false");
            _logger.debug(" error {} .", message);
            throw new BadCredentialsException(message);
        }
    }

}
