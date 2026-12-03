package cn.tolim.brainid.mgpt.permission.data;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import cn.tolim.brainid.communal.data.authz.decision.AccessMode;
import cn.tolim.brainid.communal.data.authz.decision.AuthorizationDecisionService;
import cn.tolim.brainid.communal.data.authz.decision.AuthorizationSubject;
import cn.tolim.brainid.communal.data.authz.decision.DataDefault;
import cn.tolim.brainid.communal.data.authz.decision.DecisionContext;
import cn.tolim.brainid.communal.data.authz.decision.DecisionMode;
import cn.tolim.brainid.communal.data.authz.decision.DecisionRequest;
import cn.tolim.brainid.communal.data.authz.decision.DecisionResult;
import cn.tolim.brainid.communal.data.authz.decision.AuthorizationApplication;
import cn.tolim.brainid.communal.data.authz.decision.DecisionVersion;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.communal.data.permissions.entity.Roles;
import cn.tolim.brainid.communal.data.permissions.service.RolesService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.OffsetDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthorizationSimulationApplicationServiceTest {

    private AuthorizationDecisionService decisionService;
    private UserInfoService userInfoService;
    private AppsService appsService;
    private RolesService rolesService;
    private AuthorizationSimulationApplicationService service;
    private UserInfo currentUser;

    @BeforeEach
    void setUp() {
        decisionService = mock(AuthorizationDecisionService.class);
        userInfoService = mock(UserInfoService.class);
        appsService = mock(AppsService.class);
        rolesService = mock(RolesService.class);
        service = new AuthorizationSimulationApplicationService(
                decisionService, userInfoService, appsService, rolesService);
        currentUser = new UserInfo();
        currentUser.setId("admin-1");
        currentUser.setInstId("inst-1");
        UserInfo subject = new UserInfo();
        subject.setId("u-1");
        subject.setUsername("alice");
        subject.setDisplayName("Alice");
        subject.setDepartmentId("d-1");
        subject.setInstId("inst-1");
        subject.setStatus(1);
        when(userInfoService.get("u-1", "inst-1")).thenReturn(subject);
        Apps application = new Apps();
        application.setId("app-1");
        application.setInstId("inst-1");
        when(appsService.get("app-1")).thenReturn(application);
    }

    @Test
    void simulationUsesStoredUserAndForcesProvenance() {
        Roles admin = new Roles();
        admin.setId("ROLE_ADMINISTRATORS");
        when(rolesService.queryRolesByUserId("u-1", "inst-1"))
                .thenReturn(List.of(admin));
        when(decisionService.decide(any(DecisionContext.class), any(DecisionRequest.class)))
                .thenAnswer(invocation -> result(invocation.getArgument(0)));
        AuthorizationSimulationRequest request = new AuthorizationSimulationRequest(
                "u-1", "app-1",
                List.of(new AuthorizationSimulationRequest.Item(
                        "api:order:read", null)),
                null);

        AuthorizationSimulationResponse response = service.simulate(request, currentUser);

        ArgumentCaptor<DecisionContext> context = ArgumentCaptor.forClass(DecisionContext.class);
        ArgumentCaptor<DecisionRequest> decisionRequest =
                ArgumentCaptor.forClass(DecisionRequest.class);
        verify(decisionService).decide(context.capture(), decisionRequest.capture());
        assertThat(context.getValue().administrator()).isTrue();
        assertThat(decisionRequest.getValue().includeProvenance()).isTrue();
        assertThat(response.allowed()).isTrue();
    }

    @Test
    void crossTenantApplicationIsRejectedBeforeDecision() {
        Apps foreign = new Apps();
        foreign.setId("app-1");
        foreign.setInstId("inst-2");
        when(appsService.get("app-1")).thenReturn(foreign);
        AuthorizationSimulationRequest request = new AuthorizationSimulationRequest(
                "u-1", "app-1",
                List.of(new AuthorizationSimulationRequest.Item("api:order:read", null)),
                null);

        assertThatThrownBy(() -> service.simulate(request, currentUser))
                .isInstanceOf(NotFoundException.class);
        verify(decisionService, never()).decide(any(), any());
    }

    private static DecisionResult result(DecisionContext context) {
        AuthorizationSubject subject = new AuthorizationSubject(
                context.userId(), context.username(), context.displayName(),
                context.departmentId(), context.instId(), context.administrator(),
                context.subjectEnabled());
        return new DecisionResult(
                true, DecisionMode.ALL, subject,
                new AuthorizationApplication("app-1", "Portal", "inst-1",
                        AccessMode.OPEN, DataDefault.ALL, 1),
                List.of(), new DecisionVersion(1, 1), OffsetDateTime.now());
    }
}
