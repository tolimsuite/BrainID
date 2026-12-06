package cn.tolim.brainid.mgpt.identity;

import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.event.AuditEventPublisher;
import cn.tolim.brainid.communal.data.eventsourcing.Actor;
import cn.tolim.brainid.communal.data.eventsourcing.ActorResolver;
import cn.tolim.brainid.communal.data.eventsourcing.user.UserCommandService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.communal.data.idm.userops.UserMergeRepository;
import cn.tolim.brainid.communal.data.idm.userops.UserMergeResult;
import cn.tolim.brainid.mgpt.authorization.ConsoleScopeGuard;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UserMergeApplicationServiceTest {

    private UserInfoService userInfoService;
    private ConsoleScopeGuard scopeGuard;
    private UserMergeRepository userMergeRepository;
    private UserCommandService userCommandService;
    private ActorResolver actorResolver;
    private AuditEventPublisher auditEventPublisher;
    private UserMergeApplicationService service;
    private UserInfo currentUser;

    @BeforeEach
    void setUp() {
        userInfoService = mock(UserInfoService.class);
        scopeGuard = mock(ConsoleScopeGuard.class);
        userMergeRepository = mock(UserMergeRepository.class);
        userCommandService = mock(UserCommandService.class);
        actorResolver = mock(ActorResolver.class);
        auditEventPublisher = mock(AuditEventPublisher.class);
        service = new UserMergeApplicationService(userInfoService, scopeGuard,
                userMergeRepository, userCommandService, actorResolver, auditEventPublisher);
        currentUser = new UserInfo();
        currentUser.setId("admin-1");
        currentUser.setUsername("admin");
        currentUser.setInstId("inst-1");
        when(scopeGuard.isInstanceAdmin(currentUser)).thenReturn(true);
        when(actorResolver.resolve()).thenReturn(Actor.SYSTEM);
    }

    @Test
    void mergeMovesRelationsAndMarksSourceDeleted() {
        UserInfo target = user("target-1", ConstsStatus.ACTIVE);
        UserInfo source = user("source-1", ConstsStatus.ACTIVE);
        when(userInfoService.get("target-1", "inst-1")).thenReturn(target);
        when(userInfoService.get("source-1", "inst-1")).thenReturn(source);
        UserMergeResult result = new UserMergeResult(List.of("wechat"), 2, 3, 1, 1, 2, 0, 1, 1);
        when(userMergeRepository.merge("inst-1", "source-1", "target-1", "target-1"))
                .thenReturn(result);

        UserMergeView view = service.merge("target-1",
                new UserMergeRequest("source-1"), currentUser);

        verify(userCommandService).updateStatus(
                "inst-1", source, ConstsStatus.DELETE, Actor.SYSTEM);
        verify(auditEventPublisher).publish(eq("inst-1"), any(), eq("admin-1"), eq("admin"),
                eq("USER_MERGED"), eq("user"), eq("target-1"), any());
        assertThat(view.targetUserId()).isEqualTo("target-1");
        assertThat(view.sourceUserId()).isEqualTo("source-1");
        assertThat(view.socialProviderConflicts()).containsExactly("wechat");
        assertThat(view.passkeysMoved()).isEqualTo(3);
        assertThat(view.roleMembershipConflicts()).isEqualTo(1);
        assertThat(view.tagConflicts()).isEqualTo(1);
    }

    @Test
    void mergeRejectsMergingUserIntoItself() {
        assertThatThrownBy(() -> service.merge("user-1",
                new UserMergeRequest("user-1"), currentUser))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("cannot be merged into itself");
        verify(userMergeRepository, never()).merge(any(), any(), any(), any());
    }

    @Test
    void mergeRejectsDeletedSource() {
        when(userInfoService.get("target-1", "inst-1"))
                .thenReturn(user("target-1", ConstsStatus.ACTIVE));
        when(userInfoService.get("source-1", "inst-1"))
                .thenReturn(user("source-1", ConstsStatus.DELETE));

        assertThatThrownBy(() -> service.merge("target-1",
                new UserMergeRequest("source-1"), currentUser))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("already deleted");
    }

    @Test
    void mergeRejectsInactiveTarget() {
        when(userInfoService.get("target-1", "inst-1"))
                .thenReturn(user("target-1", ConstsStatus.INACTIVE));
        when(userInfoService.get("source-1", "inst-1"))
                .thenReturn(user("source-1", ConstsStatus.ACTIVE));

        assertThatThrownBy(() -> service.merge("target-1",
                new UserMergeRequest("source-1"), currentUser))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("target user is not active");
    }

    @Test
    void mergeRejectsSourceFromAnotherTenant() {
        when(userInfoService.get("target-1", "inst-1"))
                .thenReturn(user("target-1", ConstsStatus.ACTIVE));
        when(userInfoService.get("source-9", "inst-1")).thenReturn(null);

        assertThatThrownBy(() -> service.merge("target-1",
                new UserMergeRequest("source-9"), currentUser))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("User was not found");
    }

    @Test
    void mergeRejectsSourceOutsideOrganizationScope() {
        UserInfo source = user("source-1", ConstsStatus.ACTIVE);
        when(userInfoService.get("target-1", "inst-1"))
                .thenReturn(user("target-1", ConstsStatus.ACTIVE));
        when(userInfoService.get("source-1", "inst-1")).thenReturn(source);
        org.mockito.Mockito.doThrow(new NotFoundException("USER_NOT_FOUND",
                        "User was not found: source-1"))
                .when(scopeGuard).requireUserScope(currentUser, source);

        assertThatThrownBy(() -> service.merge("target-1",
                new UserMergeRequest("source-1"), currentUser))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void mergePublishesTargetOrganization() {
        UserInfo target = user("target-1", ConstsStatus.ACTIVE);
        target.setOrgId("org-7");
        when(userInfoService.get("target-1", "inst-1")).thenReturn(target);
        when(userInfoService.get("source-1", "inst-1"))
                .thenReturn(user("source-1", ConstsStatus.ACTIVE));
        when(userMergeRepository.merge(any(), any(), any(), any()))
                .thenReturn(new UserMergeResult(List.of(), 0, 0, 0, 0, 0, 0, 0, 0));

        service.merge("target-1", new UserMergeRequest("source-1"), currentUser);

        verify(auditEventPublisher).publish(eq("inst-1"), eq("org-7"), eq("admin-1"),
                eq("admin"), eq("USER_MERGED"), eq("user"), eq("target-1"), any());
    }

    private static UserInfo user(String id, int status) {
        UserInfo user = new UserInfo();
        user.setId(id);
        user.setUsername(id);
        user.setInstId("inst-1");
        user.setStatus(status);
        return user;
    }
}