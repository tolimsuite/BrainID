package cn.tolim.brainid.uc;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.event.AuditEventPublisher;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.privacy.AuditSummary;
import cn.tolim.brainid.communal.data.idm.privacy.GdprRequest;
import cn.tolim.brainid.communal.data.idm.privacy.GdprRequestStatus;
import cn.tolim.brainid.communal.data.idm.privacy.GdprRequestStore;
import cn.tolim.brainid.communal.data.idm.privacy.GdprRequestType;
import cn.tolim.brainid.communal.data.idm.privacy.PrivacyExportService;
import cn.tolim.brainid.communal.data.idm.privacy.UserPrivacyExport;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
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
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UcPrivacyServiceTest {

    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");

    private UserInfoService userInfoService;
    private PrivacyExportService privacyExportService;
    private GdprRequestStore gdprRequestStore;
    private AuditEventPublisher auditEventPublisher;
    private UcPrivacyService service;
    private UserInfo currentUser;

    @BeforeEach
    void setUp() {
        userInfoService = mock(UserInfoService.class);
        privacyExportService = mock(PrivacyExportService.class);
        gdprRequestStore = mock(GdprRequestStore.class);
        auditEventPublisher = mock(AuditEventPublisher.class);
        service = new UcPrivacyService(userInfoService, privacyExportService, gdprRequestStore,
                auditEventPublisher, Clock.fixed(NOW, ZoneOffset.UTC));
        currentUser = new UserInfo();
        currentUser.setId("user-1");
        currentUser.setUsername("alice");
        currentUser.setInstId("inst-1");
        when(userInfoService.get("user-1", "inst-1")).thenReturn(user());
    }

    @Test
    void deleteRequestRequiresExplicitConfirmation() {
        assertThatThrownBy(() -> service.create("DELETE", null, currentUser))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("explicit confirmation");
        assertThatThrownBy(() -> service.create("DELETE", false, currentUser))
                .isInstanceOf(ValidationException.class);
        verify(gdprRequestStore, never()).insert(any());
    }

    @Test
    void deleteRequestIsStoredAsPendingAndAudited() {
        GdprRequest request = service.create("delete", true, currentUser);

        ArgumentCaptor<GdprRequest> captor = ArgumentCaptor.forClass(GdprRequest.class);
        verify(gdprRequestStore).insert(captor.capture());
        assertThat(captor.getValue().instId()).isEqualTo("inst-1");
        assertThat(captor.getValue().userId()).isEqualTo("user-1");
        assertThat(captor.getValue().username()).isEqualTo("alice");
        assertThat(captor.getValue().type()).isEqualTo(GdprRequestType.DELETE);
        assertThat(captor.getValue().status()).isEqualTo(GdprRequestStatus.PENDING);
        assertThat(captor.getValue().requestedDate()).isEqualTo(NOW);
        assertThat(request.id()).isEqualTo(captor.getValue().id());
        verify(auditEventPublisher).publish(eq("inst-1"), eq("org-1"), eq("user-1"),
                eq("alice"), eq("GDPR_REQUEST_CREATED"), eq("gdpr_request"),
                eq(request.id()), any());
    }

    @Test
    void exportRequestDoesNotRequireConfirmation() {
        GdprRequest request = service.create("EXPORT", null, currentUser);

        assertThat(request.type()).isEqualTo(GdprRequestType.EXPORT);
        verify(gdprRequestStore).insert(any());
    }

    @Test
    void createRejectsPendingRequestOfTheSameType() {
        when(gdprRequestStore.existsPending("inst-1", "user-1", GdprRequestType.DELETE))
                .thenReturn(true);

        assertThatThrownBy(() -> service.create("DELETE", true, currentUser))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("already exists");
    }

    @Test
    void createRejectsUnknownRequestType() {
        assertThatThrownBy(() -> service.create("ERASE", true, currentUser))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("EXPORT or DELETE");
    }

    @Test
    void exportReturnsTheCurrentTenantData() {
        UserPrivacyExport export = export();
        when(privacyExportService.export(any())).thenReturn(export);

        UserPrivacyExport result = service.export(currentUser);

        assertThat(result).isSameAs(export);
        verify(privacyExportService).export(argThat(user -> "user-1".equals(user.getId())
                && "inst-1".equals(user.getInstId())));
    }

    @Test
    void requestsListsOnlyTheCurrentUserHistory() {
        when(gdprRequestStore.page("inst-1", "user-1", null, null, null, 0, 20))
                .thenReturn(List.of(request(GdprRequestType.EXPORT, "user-1")));
        when(gdprRequestStore.count("inst-1", "user-1", null, null, null)).thenReturn(1L);

        UcPrivacyViews.RequestPage page = service.requests(null, null, null, null, currentUser);

        assertThat(page.rows()).extracting(UcPrivacyViews.RequestView::id)
                .containsExactly("request-1");
        assertThat(page.total()).isEqualTo(1L);
        assertThat(page.page()).isEqualTo(1);
        assertThat(page.size()).isEqualTo(20);
        verify(gdprRequestStore).page("inst-1", "user-1", null, null, null, 0, 20);
        verify(gdprRequestStore).count("inst-1", "user-1", null, null, null);
    }

    @Test
    void requestsFiltersByTrimmedTypeAndParsedStatusWithinTheCurrentUser() {
        when(gdprRequestStore.page("inst-1", "user-1", GdprRequestType.DELETE,
                GdprRequestStatus.COMPLETED, null, 0, 20)).thenReturn(List.of());
        when(gdprRequestStore.count("inst-1", "user-1", GdprRequestType.DELETE,
                GdprRequestStatus.COMPLETED, null)).thenReturn(0L);

        UcPrivacyViews.RequestPage page = service.requests(1, 20, " delete ", "completed",
                currentUser);

        assertThat(page.rows()).isEmpty();
        assertThat(page.total()).isZero();
        verify(gdprRequestStore).page("inst-1", "user-1", GdprRequestType.DELETE,
                GdprRequestStatus.COMPLETED, null, 0, 20);
        verify(gdprRequestStore).count("inst-1", "user-1", GdprRequestType.DELETE,
                GdprRequestStatus.COMPLETED, null);
    }

    @Test
    void requestsRejectsAnUnknownType() {
        assertThatThrownBy(() -> service.requests(null, null, "ERASE", null, currentUser))
                .isInstanceOf(ValidationException.class)
                .hasFieldOrPropertyWithValue("code", "GDPR_REQUEST_TYPE_INVALID");
        verify(gdprRequestStore, never()).page(any(), any(), any(), any(), any(), anyInt(),
                anyInt());
    }

    @Test
    void requestsRejectsAnUnknownStatus() {
        assertThatThrownBy(() -> service.requests(null, null, null, "ARCHIVED", currentUser))
                .isInstanceOf(ValidationException.class)
                .hasFieldOrPropertyWithValue("code", "GDPR_REQUEST_STATUS_INVALID");
        verify(gdprRequestStore, never()).count(any(), any(), any(), any(), any());
    }

    @Test
    void getRejectsRequestOwnedByAnotherUser() {
        when(gdprRequestStore.findById("request-1", "inst-1"))
                .thenReturn(request(GdprRequestType.EXPORT, "user-2"));

        assertThatThrownBy(() -> service.get("request-1", currentUser))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("GDPR request was not found");
    }

    private static UserInfo user() {
        UserInfo user = new UserInfo();
        user.setId("user-1");
        user.setUsername("alice");
        user.setInstId("inst-1");
        user.setOrgId("org-1");
        user.setStatus(1);
        return user;
    }

    private static GdprRequest request(GdprRequestType type, String userId) {
        return new GdprRequest("request-1", "inst-1", userId, "alice", type,
                GdprRequestStatus.PENDING, NOW, null, null);
    }

    private static UserPrivacyExport export() {
        return new UserPrivacyExport(NOW,
                new UserPrivacyExport.Profile("user-1", "alice", "Alice", null, null, null,
                        "alice@example.test", null, "Customer", null, null, null, null,
                        "org-1", "en_US", "UTC", "en", 1, NOW, NOW),
                List.of(), List.of(), List.of(), new AuditSummary(0, null, List.of()),
                List.of());
    }
}