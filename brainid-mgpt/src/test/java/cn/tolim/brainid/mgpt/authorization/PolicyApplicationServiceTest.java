package cn.tolim.brainid.mgpt.authorization;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import cn.tolim.brainid.communal.data.authorization.ConsoleRole;
import cn.tolim.brainid.communal.data.authorization.ConsoleRoleResolver;
import cn.tolim.brainid.communal.data.authorization.PolicyDefinition;
import cn.tolim.brainid.communal.data.authorization.PolicyEngine;
import cn.tolim.brainid.communal.data.eventsourcing.Actor;
import cn.tolim.brainid.communal.data.eventsourcing.ActorResolver;
import cn.tolim.brainid.communal.data.eventsourcing.policy.PolicyCommandService;
import cn.tolim.brainid.communal.data.eventsourcing.policy.PolicyState;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.communal.data.organization.service.OrganizationsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class PolicyApplicationServiceTest {

    private static final Actor ACTOR = new Actor("admin-1", "admin");

    private ConsoleRoleResolver consoleRoleResolver;
    private UserInfoService userInfoService;
    private PolicyCommandService policyCommandService;
    private PolicyApplicationService service;
    private UserInfo currentUser;

    @BeforeEach
    void setUp() {
        consoleRoleResolver = mock(ConsoleRoleResolver.class);
        userInfoService = mock(UserInfoService.class);
        policyCommandService = mock(PolicyCommandService.class);
        ActorResolver actorResolver = mock(ActorResolver.class);
        when(actorResolver.resolve()).thenReturn(ACTOR);
        service = new PolicyApplicationService(mock(PolicyEngine.class), consoleRoleResolver,
                userInfoService, mock(AppsService.class), mock(OrganizationsService.class),
                policyCommandService, actorResolver);
        currentUser = new UserInfo();
        currentUser.setId("admin-1");
        currentUser.setUsername("admin");
        currentUser.setInstId("inst-1");
    }

    @Test
    void createDelegatesTheRuleToTheCommandService() {
        when(policyCommandService.add(eq("inst-1"), any(PolicyDefinition.class), eq("admin-1"),
                eq(ACTOR))).thenReturn(new PolicyState("rule-1", "p", "user:sara", "brainid",
                "app-1", "read", "allow", null, null, "admin-1"));

        PolicyViews.PolicyView created = service.create(new PolicyViews.PolicyCreateRequest(
                "p", "user:sara", "brainid", "app-1", null, " allow ", null, null), currentUser);

        ArgumentCaptor<PolicyDefinition> definition =
                ArgumentCaptor.forClass(PolicyDefinition.class);
        verify(policyCommandService).add(eq("inst-1"), definition.capture(), eq("admin-1"),
                eq(ACTOR));
        assertThat(definition.getValue().v3()).isEmpty();
        assertThat(definition.getValue().v4()).isEqualTo("allow");
        assertThat(created.id()).isEqualTo("rule-1");
        assertThat(created.ptype()).isEqualTo("p");
        assertThat(created.createdDate()).isNotNull();
    }

    @Test
    void deleteDelegatesTheRemovalToTheCommandService() {
        service.delete("rule-1", currentUser);

        verify(policyCommandService).delete("inst-1", "rule-1", ACTOR);
    }

    @Test
    void addConsoleMemberAppendsAGroupingRule() {
        when(userInfoService.get("user-1", "inst-1")).thenReturn(user("user-1"));
        when(policyCommandService.add(eq("inst-1"), any(PolicyDefinition.class), eq("admin-1"),
                eq(ACTOR))).thenReturn(new PolicyState("rule-1", "g", "user-1",
                "console:instance_admin", "inst-1", "", null, null, null, "admin-1"));

        PolicyViews.ConsoleMemberView member = service.addConsoleMember(
                new PolicyViews.ConsoleMemberCreateRequest("user-1",
                        ConsoleRole.INSTANCE_ADMIN, "inst-1"), currentUser);

        ArgumentCaptor<PolicyDefinition> definition =
                ArgumentCaptor.forClass(PolicyDefinition.class);
        verify(policyCommandService).add(eq("inst-1"), definition.capture(), eq("admin-1"),
                eq(ACTOR));
        assertThat(definition.getValue().ptype()).isEqualTo("g");
        assertThat(definition.getValue().v0()).isEqualTo("user-1");
        assertThat(definition.getValue().v1()).isEqualTo("console:instance_admin");
        assertThat(definition.getValue().v2()).isEqualTo("inst-1");
        assertThat(member.id()).isEqualTo("rule-1");
        assertThat(member.role()).isEqualTo(ConsoleRole.INSTANCE_ADMIN);
        assertThat(member.scopeId()).isEqualTo("inst-1");
    }

    @Test
    void addConsoleMemberRejectsAForeignScope() {
        when(userInfoService.get("user-1", "inst-1")).thenReturn(user("user-1"));

        assertThatThrownBy(() -> service.addConsoleMember(
                new PolicyViews.ConsoleMemberCreateRequest("user-1",
                        ConsoleRole.INSTANCE_ADMIN, "inst-2"), currentUser))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("CONSOLE_SCOPE_INVALID"));
        verifyNoInteractions(policyCommandService);
    }

    @Test
    void removeConsoleMemberDeletesTheMatchingGroupingRule() {
        when(userInfoService.get("user-1", "inst-1")).thenReturn(user("user-1"));
        when(consoleRoleResolver.memberships("inst-1", "user-1")).thenReturn(List.of(
                new ConsoleRoleResolver.ConsoleMembership("user-1", ConsoleRole.ORG_ADMIN,
                        "org-1", "rule-1")));

        service.removeConsoleMember("user-1", ConsoleRole.ORG_ADMIN, "org-1", currentUser);

        verify(policyCommandService).delete("inst-1", "rule-1", ACTOR);
    }

    @Test
    void removeConsoleMemberRejectsAnUnknownMembership() {
        when(userInfoService.get("user-1", "inst-1")).thenReturn(user("user-1"));
        when(consoleRoleResolver.memberships("inst-1", "user-1")).thenReturn(List.of());

        assertThatThrownBy(() -> service.removeConsoleMember("user-1",
                ConsoleRole.ORG_ADMIN, "org-1", currentUser))
                .isInstanceOfSatisfying(NotFoundException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("CONSOLE_MEMBER_NOT_FOUND"));
        verifyNoInteractions(policyCommandService);
    }

    private static UserInfo user(String id) {
        UserInfo user = new UserInfo();
        user.setId(id);
        user.setUsername("sara");
        user.setDisplayName("Sara");
        return user;
    }
}