package cn.tolim.brainid.mgpt.privacy;

import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.event.AuditEventPublisher;
import cn.tolim.brainid.communal.data.eventsourcing.Actor;
import cn.tolim.brainid.communal.data.eventsourcing.ActorResolver;
import cn.tolim.brainid.communal.data.eventsourcing.user.UserCommandService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.privacy.AuditSummary;
import cn.tolim.brainid.communal.data.idm.privacy.GdprRequest;
import cn.tolim.brainid.communal.data.idm.privacy.GdprRequestStatus;
import cn.tolim.brainid.communal.data.idm.privacy.GdprRequestStore;
import cn.tolim.brainid.communal.data.idm.privacy.GdprRequestType;
import cn.tolim.brainid.communal.data.idm.privacy.PrivacyExportService;
import cn.tolim.brainid.communal.data.idm.privacy.UserPrivacyExport;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.mgpt.authorization.ConsoleScopeGuard;
import cn.tolim.brainid.mgpt.support.PageResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class GdprRequestApplicationServiceTest {

    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");

    private GdprRequestStore gdprRequestStore;
    private UserInfoService userInfoService;
    private ConsoleScopeGuard scopeGuard;
    private PrivacyExportService privacyExportService;
    private UserCommandService userCommandService;
    private ActorResolver actorResolver;
    private AuditEventPublisher auditEventPublisher;
    private GdprRequestApplicationService service;
    private UserInfo currentUser;

    @BeforeEach
    void setUp() {
        gdprRequestStore = mock(GdprRequestStore.class);
        userInfoService = mock(UserInfoService.class);
        scopeGuard = mock(ConsoleScopeGuard.class);
        privacyExportService = mock(PrivacyExportService.class);
        userCommandService = mock(UserCommandService.class);
        actorResolver = mock(ActorResolver.class);
        auditEventPublisher = mock(AuditEventPublisher.class);
        service = new GdprRequestApplicationService(gdprRequestStore, userInfoService,
                scopeGuard, privacyExportService, userCommandService, actorResolver,
                auditEventPublisher, Clock.fixed(NOW, ZoneOffset.UTC));
        currentUser = new UserInfo();
        currentUser.setId("admin-1");
        currentUser.setUsername("admin");
        currentUser.setInstId("inst-1");
        when(scopeGuard.isInstanceAdmin(currentUser)).thenReturn(true);
        when(actorResolver.resolve()).thenReturn(Actor.SYSTEM);
    }

    @Test
    void exportExecutionStoresExportJsonWithoutSecrets() {
        GdprRequest request = request(GdprRequestType.EXPORT, GdprRequestStatus.PENDING);
        when(gdprRequestStore.findById("request-1", "inst-1")).thenReturn(request);
        when(userInfoService.get("user-1", "inst-1"))
                .thenReturn(user("user-1", ConstsStatus.ACTIVE));
        when(privacyExportService.export(any())).thenReturn(export());
        when(gdprRequestStore.complete(eq("request-1"), eq("inst-1"), eq(NOW), any()))
                .thenReturn(true);

        PrivacyViews.GdprRequestDetail detail = service.execute("request-1", currentUser);

        ArgumentCaptor<String> storedDetail = ArgumentCaptor.forClass(String.class);
        verify(gdprRequestStore).complete(eq("request-1"), eq("inst-1"), eq(NOW),
                storedDetail.capture());
        assertThat(storedDetail.getValue())
                .contains("\"username\":\"alice\"")
                .doesNotContain("password")
                .doesNotContain("decipherable")
                .doesNotContain("sharedSecret")
                .doesNotContain("accessToken")
                .doesNotContain("publicKey")
                .doesNotContain("credentialId");
        assertThat(detail.status()).isEqualTo("COMPLETED");
        verify(auditEventPublisher).publish(eq("inst-1"), any(), eq("admin-1"), eq("admin"),
                eq("GDPR_EXPORT_COMPLETED"), eq("gdpr_request"), eq("request-1"), any());
    }

    @Test
    void deleteExecutionSoftDeletesUserAndAudits() {
        GdprRequest request = request(GdprRequestType.DELETE, GdprRequestStatus.PENDING);
        UserInfo user = user("user-1", ConstsStatus.ACTIVE);
        when(gdprRequestStore.findById("request-1", "inst-1")).thenReturn(request);
        when(userInfoService.get("user-1", "inst-1")).thenReturn(user);
        when(gdprRequestStore.complete(eq("request-1"), eq("inst-1"), eq(NOW), any()))
                .thenReturn(true);

        PrivacyViews.GdprRequestDetail detail = service.execute("request-1", currentUser);

        verify(userCommandService).updateStatus(
                "inst-1", user, ConstsStatus.DELETE, Actor.SYSTEM);
        assertThat(detail.detail()).contains("\"softDeleted\":true");
        verify(auditEventPublisher).publish(eq("inst-1"), any(), eq("admin-1"), eq("admin"),
                eq("GDPR_DELETE_COMPLETED"), eq("gdpr_request"), eq("request-1"), any());
    }

    @Test
    void executionRejectsCompletedRequest() {
        when(gdprRequestStore.findById("request-1", "inst-1"))
                .thenReturn(request(GdprRequestType.DELETE, GdprRequestStatus.COMPLETED));

        assertThatThrownBy(() -> service.execute("request-1", currentUser))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("not pending");
    }

    @Test
    void fetchRestrictsOrganizationAdministratorsToScopes() {
        when(scopeGuard.isInstanceAdmin(currentUser)).thenReturn(false);
        when(scopeGuard.orgScopes(currentUser)).thenReturn(Set.of("org-1"));
        when(gdprRequestStore.page("inst-1", null, null, null, Set.of("org-1"), 0, 20))
                .thenReturn(List.of(request(GdprRequestType.EXPORT, GdprRequestStatus.PENDING)));
        when(gdprRequestStore.count("inst-1", null, null, null, Set.of("org-1")))
                .thenReturn(1L);

        PageResult<PrivacyViews.GdprRequestView> page = service.fetch(
                new PrivacyViews.GdprRequestQuery(null, null, null, null, null), currentUser);

        assertThat(page.rows()).extracting(PrivacyViews.GdprRequestView::id)
                .containsExactly("request-1");
        verify(gdprRequestStore).page("inst-1", null, null, null, Set.of("org-1"), 0, 20);
    }

    @Test
    void fetchReturnsEmptyPageWhenAdministratorHasNoScopes() {
        when(scopeGuard.isInstanceAdmin(currentUser)).thenReturn(false);
        when(scopeGuard.orgScopes(currentUser)).thenReturn(Set.of());

        PageResult<PrivacyViews.GdprRequestView> page = service.fetch(
                new PrivacyViews.GdprRequestQuery(null, null, null, null, null), currentUser);

        assertThat(page.rows()).isEmpty();
        assertThat(page.records()).isZero();
    }

    @Test
    void fetchRejectsUnknownTypeFilter() {
        assertThatThrownBy(() -> service.fetch(
                new PrivacyViews.GdprRequestQuery(null, "ERASE", null, null, null),
                currentUser))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("EXPORT or DELETE");
    }

    @Test
    void getRejectsRequestOutsideOrganizationScope() {
        when(scopeGuard.isInstanceAdmin(currentUser)).thenReturn(false);
        when(gdprRequestStore.findById("request-1", "inst-1"))
                .thenReturn(request(GdprRequestType.EXPORT, GdprRequestStatus.PENDING));
        UserInfo user = user("user-1", ConstsStatus.ACTIVE);
        user.setOrgId("org-9");
        when(userInfoService.get("user-1", "inst-1")).thenReturn(user);
        doThrow(new NotFoundException("USER_NOT_FOUND", "User was not found: user-1"))
                .when(scopeGuard).requireUserScope(currentUser, user);

        assertThatThrownBy(() -> service.get("request-1", currentUser))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void getRejectsUnknownRequest() {
        when(gdprRequestStore.findById("missing", "inst-1")).thenReturn(null);

        assertThatThrownBy(() -> service.get("missing", currentUser))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("GDPR request was not found");
    }

    private static GdprRequest request(GdprRequestType type, GdprRequestStatus status) {
        return new GdprRequest("request-1", "inst-1", "user-1", "alice", type, status,
                NOW, status == GdprRequestStatus.COMPLETED ? NOW : null, null);
    }

    private static UserInfo user(String id, int status) {
        UserInfo user = new UserInfo();
        user.setId(id);
        user.setUsername("alice");
        user.setInstId("inst-1");
        user.setOrgId("org-1");
        user.setStatus(status);
        return user;
    }

    private static UserPrivacyExport export() {
        return new UserPrivacyExport(
                NOW,
                new UserPrivacyExport.Profile("user-1", "alice", "Alice", null, null, null,
                        "alice@example.test", null, "Customer", null, null, null, null,
                        "org-1", "en_US", "UTC", "en", 1, NOW, NOW),
                List.of(new UserPrivacyExport.SocialBinding("wechat", "WeChat", NOW)),
                List.of(),
                List.of(),
                new AuditSummary(0, null, List.of()),
                List.of());
    }
}