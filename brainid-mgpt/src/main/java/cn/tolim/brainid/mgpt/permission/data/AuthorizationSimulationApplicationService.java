package cn.tolim.brainid.mgpt.permission.data;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import cn.tolim.brainid.communal.data.authz.decision.AuthorizationDecisionService;
import cn.tolim.brainid.communal.data.authz.decision.AuthorizationSubject;
import cn.tolim.brainid.communal.data.authz.decision.DecisionContext;
import cn.tolim.brainid.communal.data.authz.decision.DecisionResult;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.communal.data.permissions.entity.Roles;
import cn.tolim.brainid.communal.data.permissions.service.RolesService;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class AuthorizationSimulationApplicationService {

    private static final String ADMINISTRATOR_ROLE = "ROLE_ADMINISTRATORS";

    private final AuthorizationDecisionService decisionService;
    private final UserInfoService userInfoService;
    private final AppsService appsService;
    private final RolesService rolesService;

    public AuthorizationSimulationApplicationService(
            AuthorizationDecisionService decisionService,
            UserInfoService userInfoService,
            AppsService appsService,
            RolesService rolesService) {
        this.decisionService = decisionService;
        this.userInfoService = userInfoService;
        this.appsService = appsService;
        this.rolesService = rolesService;
    }

    public AuthorizationSimulationResponse simulate(
            AuthorizationSimulationRequest request, UserInfo currentUser) {
        UserInfo user = userInfoService.get(request.userId(), currentUser.getInstId());
        if (user == null) {
            throw new NotFoundException("USER_NOT_FOUND",
                    "User was not found: " + request.userId());
        }
        Apps application = appsService.get(request.appId());
        if (application == null
                || !currentUser.getInstId().equals(application.getInstId())) {
            throw new NotFoundException("APPLICATION_NOT_FOUND",
                    "Application was not found: " + request.appId());
        }
        AuthorizationSubject subject = new AuthorizationSubject(
                user.getId(),
                user.getUsername(),
                user.getDisplayName(),
                user.getDepartmentId(),
                user.getInstId(),
                isAdministrator(user, currentUser.getInstId()),
                user.getStatus() == 1);
        DecisionContext context = request.toDomain(subject);
        DecisionResult result = decisionService.decide(
                context, request.toDomain());
        return AuthorizationSimulationResponse.from(result);
    }

    private boolean isAdministrator(UserInfo user, String instId) {
        List<Roles> roles = rolesService.queryRolesByUserId(user.getId(), instId);
        return roles.stream().anyMatch(role ->
                ADMINISTRATOR_ROLE.equalsIgnoreCase(role.getId())
                        || ADMINISTRATOR_ROLE.equalsIgnoreCase(role.getRoleCode()));
    }
}
