package cn.tolim.brainid.sso.security;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.realm.AbstractAuthenticationRealm;
import cn.tolim.brainid.communal.authentication.provider.twofactor.TwoFactorAuthenticationProvider;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.risk.LoginRiskService;
import cn.tolim.brainid.sso.accounts.AccountSelectionService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

@Service
public class LoginCompletionService {

    private final LoginRiskService loginRiskService;
    private final AbstractAuthenticationRealm authenticationRealm;
    private final AccountSelectionService accountSelectionService;
    private final TwoFactorAuthenticationProvider twoFactorAuthenticationProvider;

    public LoginCompletionService(LoginRiskService loginRiskService,
                                  AbstractAuthenticationRealm authenticationRealm,
                                  AccountSelectionService accountSelectionService,
                                  TwoFactorAuthenticationProvider twoFactorAuthenticationProvider) {
        this.loginRiskService = loginRiskService;
        this.authenticationRealm = authenticationRealm;
        this.accountSelectionService = accountSelectionService;
        this.twoFactorAuthenticationProvider = twoFactorAuthenticationProvider;
    }

    public void enforceRisk(UserInfo user) {
        HttpServletRequest request = WebContext.getRequest();
        String userAgent = request == null ? null : request.getHeader(HttpHeaders.USER_AGENT);
        loginRiskService.enforceSignIn(user, WebContext.getRequestIpAddress(), userAgent);
    }

    public void recordLogin(UserInfo user, Authentication authentication,
                            String loginType, String loginCode) {
        authenticationRealm.insertLoginHistory(user, loginType, "", loginCode,
                WebConstants.LOGIN_RESULT.SUCCESS);
        registerAccount(authentication);
    }

    public void registerAccount(Authentication authentication) {
        if (authentication != null
                && authentication.getPrincipal() instanceof SignPrincipal principal
                && principal.getTwoFactor() > 0) {
            // Entering the two-factor session must also dispatch email/SMS codes.
            twoFactorAuthenticationProvider.produceOtp(authentication);
            return;
        }
        accountSelectionService.register(authentication);
    }
}