package cn.tolim.brainid.communal.authentication.provider.impl;

import cn.tolim.brainid.communal.authentication.core.LoginCredential;
import cn.tolim.brainid.communal.authentication.core.realm.AbstractAuthenticationRealm;
import cn.tolim.brainid.communal.authentication.core.session.SessionManager;
import cn.tolim.brainid.communal.authentication.provider.AbstractAuthenticationProvider;
import cn.tolim.brainid.communal.core.config.ApplicationConfig;
import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;

public class TrustedAuthenticationProvider extends AbstractAuthenticationProvider {
    private static final Logger _logger = LoggerFactory.getLogger(TrustedAuthenticationProvider.class);

    public TrustedAuthenticationProvider() {
        super();
    }

    public TrustedAuthenticationProvider(
            AbstractAuthenticationRealm authenticationRealm,
            ApplicationConfig applicationConfig,
            SessionManager sessionManager) {
        this.authenticationRealm = authenticationRealm;
        this.applicationConfig = applicationConfig;
        this.sessionManager = sessionManager;
    }

    @Override
    public String getProviderName() {
        return "trusted" + PROVIDER_SUFFIX;
    }

    @Override
    public Authentication doAuthenticate(LoginCredential loginCredential) {
        UserInfo loadeduserInfo = loadUserInfo(loginCredential.getUsername(), "");
        // Throw BadCredentialsException for a missing user so an NPE cannot become an authentication failure.
        isUserExist(loginCredential, loadeduserInfo);
        statusValid(loginCredential, loadeduserInfo);
        // Trusted passwordless login must reject locked and inactive users.
        if (loadeduserInfo.getIsLocked() == ConstsStatus.LOCK) {
            throw new BadCredentialsException(WebContext.getI18nValue("login.error.locked"));
        } else if (loadeduserInfo.getStatus() != ConstsStatus.ACTIVE) {
            throw new BadCredentialsException(WebContext.getI18nValue("login.error.inactive"));
        }
        if (loadeduserInfo != null) {

            Authentication authentication = createOnlineTicket(loginCredential, loadeduserInfo);

            authenticationRealm.insertLoginHistory(loadeduserInfo,
                    loginCredential.getAuthType(),
                    loginCredential.getProvider(),
                    loginCredential.getCode(),
                    loginCredential.getMessage()
            );

            return authentication;
        } else {
            String i18nMessage = WebContext.getI18nValue("login.error.username");
            _logger.debug("login user {} not in this System . {}",
                    loginCredential.getUsername(), i18nMessage);
            throw new BadCredentialsException(WebContext.getI18nValue("login.error.username"));
        }
    }

}
