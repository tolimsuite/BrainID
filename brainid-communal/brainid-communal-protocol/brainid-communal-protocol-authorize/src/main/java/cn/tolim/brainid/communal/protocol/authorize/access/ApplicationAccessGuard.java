package cn.tolim.brainid.communal.protocol.authorize.access;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.web.AuthorizationUtils;
import cn.tolim.brainid.communal.data.authz.access.ApplicationAccessResult;
import cn.tolim.brainid.communal.data.authz.access.ApplicationAccessService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class ApplicationAccessGuard {
    private static final ApplicationAccessService DISABLED_SERVICE = (instId, appId, userId, administrator) -> {
        throw new IllegalStateException("Application access is disabled.");
    };

    private final ApplicationAccessService applicationAccessService;
    private final boolean enforce;

    @Autowired
    public ApplicationAccessGuard(
            ApplicationAccessService applicationAccessService,
            @Value("${brainid.authz.app-access.enforce:true}") boolean enforce) {
        this.applicationAccessService = applicationAccessService;
        this.enforce = enforce;
    }

    private ApplicationAccessGuard() {
        this.applicationAccessService = DISABLED_SERVICE;
        this.enforce = false;
    }

    public static ApplicationAccessGuard disabled() {
        return new ApplicationAccessGuard();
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

    public boolean isAllowed(String instId, String appId, String userId, boolean administrator) {
        if (!enforce) {
            return true;
        }
        ApplicationAccessResult result = applicationAccessService.check(
                instId, appId, userId, administrator);
        return result.allowed();
    }
}
