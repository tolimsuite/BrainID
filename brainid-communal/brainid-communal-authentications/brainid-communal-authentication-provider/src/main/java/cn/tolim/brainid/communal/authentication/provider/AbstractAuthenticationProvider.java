package cn.tolim.brainid.communal.authentication.provider;

import cn.tolim.brainid.communal.authentication.core.LoginCredential;
import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthTokenService;
import cn.tolim.brainid.communal.authentication.core.realm.AbstractAuthenticationRealm;
import cn.tolim.brainid.communal.authentication.core.session.Session;
import cn.tolim.brainid.communal.authentication.core.session.SessionManager;
import cn.tolim.brainid.communal.authentication.core.web.AuthorizationUtils;
import cn.tolim.brainid.communal.authentication.otp.AbstractOtpAuthn;
import cn.tolim.brainid.communal.authentication.otp.MailOtpAuthnService;
import cn.tolim.brainid.communal.core.config.ApplicationConfig;
import cn.tolim.brainid.communal.core.constant.auth.ConstsLoginType;
import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.core.constant.auth.ConstsTwoFactor;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.web.authentication.WebAuthenticationDetails;

import java.util.ArrayList;
import java.util.Set;

public abstract class AbstractAuthenticationProvider {
    private static final Logger _logger = LoggerFactory.getLogger(AbstractAuthenticationProvider.class);

    public static String PROVIDER_SUFFIX = "AuthenticationProvider";
    public static ArrayList<GrantedAuthority> grantedAdministratorsAuthoritys = new ArrayList<GrantedAuthority>();

    static {
        grantedAdministratorsAuthoritys.add(new SimpleGrantedAuthority("ROLE_ADMINISTRATORS"));
    }

    protected ApplicationConfig applicationConfig;
    protected AbstractAuthenticationRealm authenticationRealm;
    protected AbstractOtpAuthn tfaOtpAuthn;
    protected MailOtpAuthnService otpAuthnService;
    protected SessionManager sessionManager;
    protected AuthTokenService authTokenService;

    public abstract String getProviderName();

    public abstract Authentication doAuthenticate(LoginCredential authentication);

    public Authentication doTwoFactorAuthenticate(LoginCredential credential, UserInfo user) {
        throw new UnsupportedOperationException(
                getProviderName() + " does not support two-factor authentication");
    }

    @SuppressWarnings("rawtypes")
    public boolean supports(Class authentication) {
        return (UsernamePasswordAuthenticationToken.class.isAssignableFrom(authentication));
    }

    public Authentication authenticate(LoginCredential authentication) {
        throw new UnsupportedOperationException(
                getProviderName() + " must use doAuthenticate");
    }

    public Authentication authenticateTrusted(LoginCredential authentication) {
        throw new UnsupportedOperationException(
                getProviderName() + " does not support trusted authentication");
    }

    public UsernamePasswordAuthenticationToken createOnlineTicket(LoginCredential credential, UserInfo userInfo) {
        Session session = new Session();

        SignPrincipal principal = new SignPrincipal(userInfo, session);

        Set<GrantedAuthority> grantedAuthoritys = authenticationRealm.grantAuthority(userInfo);
        principal.setAuthenticated(true);

        for (GrantedAuthority administratorsAuthority : grantedAdministratorsAuthoritys) {
            if (grantedAuthoritys.contains(administratorsAuthority)) {
                principal.setRoleAdministrators(true);
                _logger.trace("ROLE ADMINISTRATORS Authentication .");
            }
        }
        _logger.debug("Granted Authority {}", grantedAuthoritys);

        principal.setGrantedAuthorityApps(authenticationRealm.queryAuthorizedApps(
                userInfo, principal.isRoleAdministrators()));

        UsernamePasswordAuthenticationToken authenticationToken =
                new UsernamePasswordAuthenticationToken(
                        principal,
                        "PASSWORD",
                        grantedAuthoritys
                );

        authenticationToken.setDetails(new WebAuthenticationDetails(WebContext.getRequest()));

        session.setAuthentication(authenticationToken);

        if (applicationConfig.getLoginConfig().isMfa()
                && (credential.getAuthType().equalsIgnoreCase(AuthType.NORMAL)
                || credential.isRequireMfa())
                && userInfo.getAuthnType() > ConstsTwoFactor.NONE) {
            principal.setTwoFactor(userInfo.getAuthnType());
            this.sessionManager.createTwoFactor(session.getId(), session);
        } else {
            this.sessionManager.create(session.getId(), session);
        }

        AuthorizationUtils.setAuthentication(authenticationToken);

        return authenticationToken;
    }

    public UserInfo loadUserInfo(String username, String password) {
        UserInfo userInfo = authenticationRealm.loadUserInfo(username, password);

        if (userInfo != null) {
            if (userInfo.getUserType() == "SYSTEM") {
                _logger.debug("SYSTEM User Login. ");
            } else {
                _logger.debug("User Login. ");
            }

        }

        return userInfo;
    }

    public UserInfo loadUserInfoById(String userId) {
        return authenticationRealm.loadUserInfoById(userId);
    }

    protected boolean emptyPasswordValid(String password) {
        if (null == password || "".equals(password)) {
            throw new BadCredentialsException(WebContext.getI18nValue("login.error.password.null"));
        }
        return true;
    }

    protected boolean emptyEmailValid(String email) {
        if (null == email || "".equals(email)) {
            throw new BadCredentialsException("login.error.email.null");
        }
        return true;
    }

    protected boolean emptyUsernameValid(String username) {
        if (null == username || "".equals(username)) {
            throw new BadCredentialsException(WebContext.getI18nValue("login.error.username.null"));
        }
        return true;
    }

    protected boolean isUserExist(LoginCredential loginCredential, UserInfo userInfo) {
        if (null == userInfo) {
            String i18nMessage = WebContext.getI18nValue("login.error.username");
            _logger.debug("login user  {} not in this System , message {} .", loginCredential.getUsername(), i18nMessage);
            UserInfo loginUser = new UserInfo(loginCredential.getUsername());
            loginUser.setId(loginUser.generateId());
            loginUser.setUsername(loginCredential.getUsername());
            loginUser.setDisplayName("not exist");
            loginUser.setLoginCount(0);
            authenticationRealm.insertLoginHistory(
                    loginUser,
                    ConstsLoginType.LOCAL,
                    "",
                    i18nMessage,
                    WebConstants.LOGIN_RESULT.USER_NOT_EXIST);
            throw new BadCredentialsException(i18nMessage);
        }
        return true;
    }

    protected boolean statusValid(LoginCredential loginCredential, UserInfo userInfo) {
        if (userInfo.getIsLocked() == ConstsStatus.LOCK) {
            authenticationRealm.insertLoginHistory(
                    userInfo,
                    loginCredential.getAuthType(),
                    loginCredential.getProvider(),
                    loginCredential.getCode(),
                    WebConstants.LOGIN_RESULT.USER_LOCKED
            );
        } else if (userInfo.getStatus() != ConstsStatus.ACTIVE) {
            authenticationRealm.insertLoginHistory(
                    userInfo,
                    loginCredential.getAuthType(),
                    loginCredential.getProvider(),
                    loginCredential.getCode(),
                    WebConstants.LOGIN_RESULT.USER_INACTIVE
            );
        }
        return true;
    }

    protected boolean emptyOtpCaptchaValid(String otpCaptcha) {
        if (StringUtils.isBlank(otpCaptcha)) {
            throw new BadCredentialsException(WebContext.getI18nValue("login.error.otpCaptcha.null"));
        }
        return true;
    }

    public class AuthType {
        public static final String NORMAL = "normal";
        public static final String TFA = "tfa";
        public static final String MOBILE = "mobile";
        public static final String TRUSTED = "trusted";
        public static final String SCAN_CODE = "scancode";

        public static final String APP = "app";

        public static boolean isPublic(String authType) {
            return NORMAL.equals(authType)
                    || MOBILE.equals(authType)
                    || SCAN_CODE.equals(authType)
                    || APP.equals(authType);
        }
    }

}
