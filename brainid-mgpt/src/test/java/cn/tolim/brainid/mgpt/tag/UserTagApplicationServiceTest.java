package cn.tolim.brainid.mgpt.tag;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.data.event.AuditEventPublisher;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.communal.data.idm.usertag.UserTag;
import cn.tolim.brainid.communal.data.idm.usertag.UserTagAssignment;
import cn.tolim.brainid.communal.data.idm.usertag.UserTagStore;
import cn.tolim.brainid.mgpt.authorization.ConsoleScopeGuard;
import cn.tolim.brainid.mgpt.support.PageResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UserTagApplicationServiceTest {

    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");

    private UserTagStore userTagStore;
    private UserInfoService userInfoService;
    private ConsoleScopeGuard scopeGuard;
    private AuditEventPublisher auditEventPublisher;
    private UserTagApplicationService service;
    private UserInfo currentUser;

    @BeforeEach
    void setUp() {
        userTagStore = mock(UserTagStore.class);
        userInfoService = mock(UserInfoService.class);
        scopeGuard = mock(ConsoleScopeGuard.class);
        auditEventPublisher = mock(AuditEventPublisher.class);
        service = new UserTagApplicationService(userTagStore, userInfoService, scopeGuard,
                auditEventPublisher, Clock.fixed(NOW, ZoneOffset.UTC));
        currentUser = new UserInfo();
        currentUser.setId("admin-1");
        currentUser.setUsername("admin");
        currentUser.setInstId("inst-1");
        when(scopeGuard.isInstanceAdmin(currentUser)).thenReturn(true);
    }

    @Test
    void createStoresTenantScopedTagAndPublishesAudit() {
        when(userTagStore.findByName("inst-1", "VIP")).thenReturn(null);

        UserTagViews.UserTagView created = service.create(
                new UserTagViews.UserTagRequest(" VIP ", "#ff0000", null), currentUser);

        ArgumentCaptor<UserTag> captor = ArgumentCaptor.forClass(UserTag.class);
        verify(userTagStore).insert(captor.capture());
        UserTag stored = captor.getValue();
        assertThat(stored.instId()).isEqualTo("inst-1");
        assertThat(stored.name()).isEqualTo("VIP");
        assertThat(stored.status()).isEqualTo(1);
        assertThat(stored.createdBy()).isEqualTo("admin");
        assertThat(stored.createdDate()).isEqualTo(NOW);
        assertThat(created.id()).isEqualTo(stored.id());
        verify(auditEventPublisher).publish(eq("inst-1"), isNull(), eq("admin-1"),
                eq("admin"), eq("USER_TAG_CREATED"), eq("user_tag"), eq(stored.id()), any());
    }

    @Test
    void createRejectsDuplicateTagName() {
        when(userTagStore.findByName("inst-1", "VIP")).thenReturn(tag("tag-1", "VIP"));

        assertThatThrownBy(() -> service.create(
                new UserTagViews.UserTagRequest("VIP", null, null), currentUser))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("already exists");
    }

    @Test
    void updateRejectsTagFromAnotherTenant() {
        when(userTagStore.findById("tag-9", "inst-1")).thenReturn(null);

        assertThatThrownBy(() -> service.update("tag-9",
                new UserTagViews.UserTagRequest("VIP", null, null), currentUser))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("User tag was not found");
    }

    @Test
    void updatePersistsChangedAttributes() {
        UserTag existing = tag("tag-1", "VIP");
        when(userTagStore.findById("tag-1", "inst-1")).thenReturn(existing);
        when(userTagStore.findByName("inst-1", "Gold")).thenReturn(null);
        when(userTagStore.update(any())).thenReturn(true);

        UserTagViews.UserTagView updated = service.update("tag-1",
                new UserTagViews.UserTagRequest("Gold", "#00ff00", 0), currentUser);

        assertThat(updated.name()).isEqualTo("Gold");
        assertThat(updated.color()).isEqualTo("#00ff00");
        assertThat(updated.status()).isZero();
    }

    @Test
    void deleteRemovesTagAndAssignmentsInOneCall() {
        when(userTagStore.findById("tag-1", "inst-1")).thenReturn(tag("tag-1", "VIP"));
        when(userTagStore.delete("tag-1", "inst-1")).thenReturn(true);

        service.delete("tag-1", currentUser);

        verify(userTagStore).delete("tag-1", "inst-1");
        verify(auditEventPublisher).publish(eq("inst-1"), isNull(), eq("admin-1"),
                eq("admin"), eq("USER_TAG_DELETED"), eq("user_tag"), eq("tag-1"), any());
    }

    @Test
    void assignRejectsExistingAssignment() {
        UserInfo user = user("user-1");
        when(userInfoService.get("user-1", "inst-1")).thenReturn(user);
        when(userTagStore.findById("tag-1", "inst-1")).thenReturn(tag("tag-1", "VIP"));
        when(userTagStore.existsAssignment("inst-1", "user-1", "tag-1")).thenReturn(true);

        assertThatThrownBy(() -> service.assign("user-1", "tag-1", currentUser))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("already");
    }

    @Test
    void assignStoresAssignmentForScopedUser() {
        UserInfo user = user("user-1");
        when(userInfoService.get("user-1", "inst-1")).thenReturn(user);
        when(userTagStore.findById("tag-1", "inst-1")).thenReturn(tag("tag-1", "VIP"));

        service.assign("user-1", "tag-1", currentUser);

        ArgumentCaptor<UserTagAssignment> captor =
                ArgumentCaptor.forClass(UserTagAssignment.class);
        verify(userTagStore).assign(captor.capture());
        assertThat(captor.getValue().userId()).isEqualTo("user-1");
        assertThat(captor.getValue().tagId()).isEqualTo("tag-1");
        assertThat(captor.getValue().instId()).isEqualTo("inst-1");
        assertThat(captor.getValue().createdBy()).isEqualTo("admin");
    }

    @Test
    void assignRejectsUserOutsideOrganizationScope() {
        UserInfo user = user("user-1");
        when(userInfoService.get("user-1", "inst-1")).thenReturn(user);
        doThrow(new NotFoundException("USER_NOT_FOUND", "User was not found: user-1"))
                .when(scopeGuard).requireUserScope(currentUser, user);

        assertThatThrownBy(() -> service.assign("user-1", "tag-1", currentUser))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void unassignRejectsMissingAssignment() {
        when(userInfoService.get("user-1", "inst-1")).thenReturn(user("user-1"));
        when(userTagStore.findById("tag-1", "inst-1")).thenReturn(tag("tag-1", "VIP"));
        when(userTagStore.unassign("inst-1", "user-1", "tag-1")).thenReturn(false);

        assertThatThrownBy(() -> service.unassign("user-1", "tag-1", currentUser))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("does not carry");
    }

    @Test
    void tagsOfUserPaginatesAssignedTags() {
        when(userInfoService.get("user-1", "inst-1")).thenReturn(user("user-1"));
        when(userTagStore.tagsOfUser("inst-1", "user-1"))
                .thenReturn(List.of(tag("tag-1", "A"), tag("tag-2", "B"), tag("tag-3", "C")));

        PageResult<UserTagViews.UserTagView> page =
                service.tagsOfUser("user-1", 2, 2, currentUser);

        assertThat(page.rows()).extracting(UserTagViews.UserTagView::name).containsExactly("C");
        assertThat(page.records()).isEqualTo(3);
        assertThat(page.totalPage()).isEqualTo(2);
    }

    @Test
    void fetchPassesTheNameFilterToTheStore() {
        when(userTagStore.page("inst-1", "vip", 0, 20))
                .thenReturn(List.of(tag("tag-1", "VIP")));
        when(userTagStore.count("inst-1", "vip")).thenReturn(1L);

        PageResult<UserTagViews.UserTagView> page =
                service.fetch(null, null, "vip", currentUser);

        assertThat(page.rows()).extracting(UserTagViews.UserTagView::name).containsExactly("VIP");
        verify(userTagStore).page("inst-1", "vip", 0, 20);
        verify(userTagStore).count("inst-1", "vip");
    }

    @Test
    void fetchReturnsTenantPage() {
        when(userTagStore.page("inst-1", null, 0, 20)).thenReturn(List.of(tag("tag-1", "VIP")));
        when(userTagStore.count("inst-1", null)).thenReturn(1L);

        PageResult<UserTagViews.UserTagView> page = service.fetch(null, null, null, currentUser);

        assertThat(page.rows()).extracting(UserTagViews.UserTagView::name).containsExactly("VIP");
        verify(userTagStore).page(eq("inst-1"), isNull(), anyInt(), anyInt());
    }

    private static UserTag tag(String id, String name) {
        return new UserTag(id, "inst-1", name, "#123456", 1, "admin", NOW);
    }

    private static UserInfo user(String id) {
        UserInfo user = new UserInfo();
        user.setId(id);
        user.setUsername("user-" + id);
        user.setInstId("inst-1");
        user.setOrgId("org-1");
        return user;
    }
}