package cn.tolim.brainid.sso.kerberos;

import cn.tolim.brainid.communal.authentication.core.LoginCredential;
import cn.tolim.brainid.communal.authentication.provider.AbstractAuthenticationProvider;
import cn.tolim.brainid.communal.authentication.provider.impl.NormalAuthenticationProvider;
import cn.tolim.brainid.communal.core.constant.auth.ConstsLoginType;
import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.sso.security.LoginCompletionService;
import org.springframework.security.core.Authentication;

import java.util.List;

public final class KerberosLoginService {

    private final KerberosProperties properties;
    private final KerberosTokenValidator tokenValidator;
    private final KerberosUserDirectory userDirectory;
    private final NormalAuthenticationProvider authenticationProvider;
    private final LoginCompletionService loginCompletionService;

    public KerberosLoginService(KerberosProperties properties,
                                KerberosTokenValidator tokenValidator,
                                KerberosUserDirectory userDirectory,
                                NormalAuthenticationProvider authenticationProvider,
                                LoginCompletionService loginCompletionService) {
        this.properties = properties;
        this.tokenValidator = tokenValidator;
        this.userDirectory = userDirectory;
        this.authenticationProvider = authenticationProvider;
        this.loginCompletionService = loginCompletionService;
    }

    public Authentication authenticate(byte[] token) {
        KerberosPrincipalName principal = tokenValidator.validate(token);
        if (!properties.allowsRealm(principal.realm())) {
            throw new KerberosLoginException(
                    "The Kerberos realm " + principal.realm() + " is not allowed");
        }
        UserInfo user = resolveUser(principal.account());
        statusValid(user);
        loginCompletionService.enforceRisk(user);
        LoginCredential credential = new LoginCredential(user.getUsername(), "",
                AbstractAuthenticationProvider.AuthType.TRUSTED);
        credential.setRequireMfa(true);
        Authentication authentication = authenticationProvider.createOnlineTicket(credential, user);
        loginCompletionService.recordLogin(user, authentication, ConstsLoginType.KERBEROS,
                "kerberos");
        return authentication;
    }

    private UserInfo resolveUser(String account) {
        List<UserInfo> candidates = userDirectory.findByAccount(account);
        if (candidates.isEmpty()) {
            throw new KerberosLoginException(
                    "No BrainID account matches the Kerberos principal");
        }
        List<UserInfo> scoped = scopedToTenant(candidates);
        if (scoped.isEmpty()) {
            throw new KerberosLoginException(
                    "No BrainID account matches the Kerberos principal in the configured tenant");
        }
        if (scoped.size() > 1) {
            throw new KerberosLoginException(
                    "The Kerberos principal matches several BrainID accounts");
        }
        return scoped.get(0);
    }

    private List<UserInfo> scopedToTenant(List<UserInfo> candidates) {
        if (properties.defaultInstId().isEmpty()) {
            return candidates;
        }
        return candidates.stream()
                .filter(user -> properties.defaultInstId().equals(user.getInstId()))
                .toList();
    }

    private static void statusValid(UserInfo user) {
        if (user.getIsLocked() == ConstsStatus.LOCK) {
            throw new KerberosLoginException("The account is locked");
        }
        if (user.getStatus() != ConstsStatus.ACTIVE) {
            throw new KerberosLoginException("The account is not active");
        }
    }
}