package cn.tolim.brainid.sso.passwordless;

import cn.tolim.brainid.communal.authentication.core.LoginCredential;
import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthJwt;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthTokenService;
import cn.tolim.brainid.communal.authentication.provider.AbstractAuthenticationProvider;
import cn.tolim.brainid.communal.authentication.provider.impl.NormalAuthenticationProvider;
import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.sso.interactive.SignService;
import cn.tolim.brainid.sso.interactive.SignViews;
import cn.tolim.brainid.sso.security.LoginCompletionService;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

@Service
public class PasswordlessSessionService {

    private final NormalAuthenticationProvider authenticationProvider;
    private final PasswordlessLoginAuditor loginAuditor;
    private final AuthTokenService authTokenService;
    private final SignService signService;
    private final LoginCompletionService loginCompletionService;

    public PasswordlessSessionService(NormalAuthenticationProvider authenticationProvider,
                                      PasswordlessLoginAuditor loginAuditor,
                                      AuthTokenService authTokenService,
                                      SignService signService,
                                      LoginCompletionService loginCompletionService) {
        this.authenticationProvider = authenticationProvider;
        this.loginAuditor = loginAuditor;
        this.authTokenService = authTokenService;
        this.signService = signService;
        this.loginCompletionService = loginCompletionService;
    }

    public Authentication establish(UserInfo user) {
        if (user.getIsLocked() == ConstsStatus.LOCK) {
            throw new ValidationException("PASSWORDLESS_USER_LOCKED",
                    "The account is locked");
        }
        if (user.getStatus() != ConstsStatus.ACTIVE) {
            throw new ValidationException("PASSWORDLESS_USER_INACTIVE",
                    "The account is not active");
        }
        LoginCredential credential = new LoginCredential(
                user.getUsername(), "", AbstractAuthenticationProvider.AuthType.TRUSTED);
        // A passwordless proof alone must still clear the second factor configured for the account.
        credential.setRequireMfa(true);
        loginCompletionService.enforceRisk(user);
        Authentication authentication = authenticationProvider.createOnlineTicket(credential, user);
        loginAuditor.recordSignIn(user);
        loginCompletionService.registerAccount(authentication);
        return authentication;
    }

    public SignViews.Token establishAndView(UserInfo user) {
        Authentication authentication = establish(user);
        AuthJwt authJwt = authTokenService.genAuthJwt(authentication);
        SignPrincipal principal = (SignPrincipal) authentication.getPrincipal();
        return signService.viewToken(authJwt, principal.getUserInfo().getOrgId());
    }
}