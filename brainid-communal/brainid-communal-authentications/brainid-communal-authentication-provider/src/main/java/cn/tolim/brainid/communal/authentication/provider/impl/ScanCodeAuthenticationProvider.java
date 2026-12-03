package cn.tolim.brainid.communal.authentication.provider.impl;

import cn.tolim.brainid.communal.authentication.core.LoginCredential;
import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.realm.AbstractAuthenticationRealm;
import cn.tolim.brainid.communal.authentication.core.session.SessionManager;
import cn.tolim.brainid.communal.authentication.provider.AbstractAuthenticationProvider;
import cn.tolim.brainid.communal.authentication.provider.scancode.ScanCodeService;
import cn.tolim.brainid.communal.authentication.provider.scancode.ScanCodeState;
import cn.tolim.brainid.communal.core.constant.auth.ConstsLoginType;
import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

import java.util.Objects;

public class ScanCodeAuthenticationProvider extends AbstractAuthenticationProvider {

    private static final Logger _logger = LoggerFactory.getLogger(ScanCodeAuthenticationProvider.class);

    @Autowired
    ScanCodeService scanCodeService;

    public ScanCodeAuthenticationProvider() {
        super();
    }

    public ScanCodeAuthenticationProvider(
            AbstractAuthenticationRealm authenticationRealm,
            SessionManager sessionManager) {
        this.authenticationRealm = authenticationRealm;
        this.sessionManager = sessionManager;
    }

    @Override
    public String getProviderName() {
        return "scancode" + PROVIDER_SUFFIX;
    }

    @Override
    public Authentication doAuthenticate(LoginCredential loginCredential) {
        UsernamePasswordAuthenticationToken authenticationToken = null;

        String encodeTicket = PasswordReciprocal.getInstance().decoder(loginCredential.getUsername());

        ScanCodeState scanCodeState = scanCodeService.consume(encodeTicket);

        if (Objects.isNull(scanCodeState)) {
            return null;
        }

        SignPrincipal signPrincipal = (SignPrincipal) sessionManager.get(scanCodeState.getSessionId()).getAuthentication().getPrincipal();
        UserInfo userInfo = signPrincipal.getUserInfo();

        isUserExist(loginCredential, userInfo);

        statusValid(loginCredential, userInfo);

        authenticationToken = createOnlineTicket(loginCredential, userInfo);
        _logger.debug("'{}' authenticated successfully by {}.",
                loginCredential.getPrincipal(), getProviderName());

        authenticationRealm.insertLoginHistory(userInfo,
                ConstsLoginType.LOCAL,
                "",
                "xe00000004",
                WebConstants.LOGIN_RESULT.SUCCESS);

        return authenticationToken;
    }
}
