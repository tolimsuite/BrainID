package cn.tolim.brainid.communal.protocol.saml20.provider;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.web.AuthorizationUtils;
import cn.tolim.brainid.communal.data.authz.decision.ApplicationAccessResult;
import cn.tolim.brainid.communal.data.authz.decision.ApplicationAccessService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class SamlApplicationAccessGuard {
    private static final ApplicationAccessService DISABLED_SERVICE = (instId, appId, userId, administrator) -> {
        throw new IllegalStateException("Application access is disabled.");
    };

    private final ApplicationAccessService applicationAccessService;
    private final boolean enforce;

    @Autowired
    public SamlApplicationAccessGuard(
            ApplicationAccessService applicationAccessService,
            @Value("${brainid.authz.app-access.enforce:false}") boolean enforce) {
        this.applicationAccessService = applicationAccessService;
        this.enforce = enforce;
    }

    private SamlApplicationAccessGuard() {
        this.applicationAccessService = DISABLED_SERVICE;
        this.enforce = false;
    }

    public static SamlApplicationAccessGuard disabled() {
        return new SamlApplicationAccessGuard();
    }

    public boolean isAllowed(String appId) {
        if (!enforce) {
            return true;
        }
        SignPrincipal principal = AuthorizationUtils.getPrincipal();
        if (principal == null || !principal.isAuthenticated()) {
            return false;
        }
        ApplicationAccessResult result = applicationAccessService.check(
                principal.getInstId(),
                appId,
                principal.getUserId(),
                principal.isRoleAdministrators());
        return result.allowed();
    }
}
