package cn.tolim.brainid.mgpt.governance;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import cn.tolim.brainid.communal.data.governance.AccessReview;
import cn.tolim.brainid.communal.data.governance.AccessReviewDecision;
import cn.tolim.brainid.communal.data.governance.AccessReviewItem;
import cn.tolim.brainid.communal.data.governance.AccessReviewItemRow;
import cn.tolim.brainid.communal.data.governance.AccessReviewRepository;
import cn.tolim.brainid.communal.data.governance.AccessReviewStatus;
import cn.tolim.brainid.communal.data.governance.EffectiveRoleHolder;
import cn.tolim.brainid.communal.data.governance.EffectiveRoleQuery;
import cn.tolim.brainid.communal.data.governance.RoleGrantSource;
import cn.tolim.brainid.communal.data.history.service.HistorySystemLogsService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.permissions.entity.Roles;
import cn.tolim.brainid.communal.data.permissions.service.RolesService;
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
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class AccessReviewApplicationServiceTest {

    private static final Instant NOW = Instant.parse("2026-04-01T00:00:00Z");
    private static final Instant DUE_DATE = Instant.parse("2026-05-01T00:00:00Z");

    private AccessReviewRepository accessReviewRepository;
    private EffectiveRoleQuery effectiveRoleQuery;
    private RolesService rolesService;
    private AppsService appsService;
    private HistorySystemLogsService systemLogsService;
    private AccessReviewApplicationService service;
    private UserInfo currentUser;

    @BeforeEach
    void setUp() {
        accessReviewRepository = mock(AccessReviewRepository.class);
        effectiveRoleQuery = mock(EffectiveRoleQuery.class);
        rolesService = mock(RolesService.class);
        appsService = mock(AppsService.class);
        systemLogsService = mock(HistorySystemLogsService.class);
        service = new AccessReviewApplicationService(accessReviewRepository, effectiveRoleQuery,
                rolesService, appsService, systemLogsService, Clock.fixed(NOW, ZoneOffset.UTC));
        currentUser = new UserInfo();
        currentUser.setId("admin-1");
        currentUser.setUsername("admin");
        currentUser.setInstId("inst-1");
    }

    @Test
    @SuppressWarnings("unchecked")
    void createGeneratesPendingItemsFromEffectiveRoleHolders() {
        when(appsService.get("app-1")).thenReturn(application("app-1", "inst-1"));
        when(rolesService.get("role-a", "inst-1")).thenReturn(role("role-a", "app-1"));
        when(accessReviewRepository.insert(any(AccessReview.class))).thenAnswer(invocation -> {
            AccessReview review = invocation.getArgument(0);
            return new AccessReview("review-1", review.instId(), review.name(),
                    review.status(), review.dueDate(), review.createdBy(),
                    review.createdDate(), null);
        });
        when(effectiveRoleQuery.holders("inst-1", "app-1", List.of("role-a"))).thenReturn(
                List.of(holder("user-1", "sara", "role-a"), holder("user-2", "bob", "role-a")));

        GovernanceViews.AccessReviewView created = service.create(
                new GovernanceViews.AccessReviewRequest(" Q2 review ", DUE_DATE, "app-1",
                        List.of("role-a")), currentUser);

        ArgumentCaptor<List<AccessReviewItem>> items = ArgumentCaptor.forClass(List.class);
        verify(accessReviewRepository).insertItems(eq("review-1"), items.capture());
        assertThat(items.getValue())
                .extracting(AccessReviewItem::userId, AccessReviewItem::roleId,
                        AccessReviewItem::decision)
                .containsExactly(
                        tuple("user-1", "role-a", AccessReviewDecision.PENDING),
                        tuple("user-2", "role-a", AccessReviewDecision.PENDING));
        assertThat(created.id()).isEqualTo("review-1");
        assertThat(created.name()).isEqualTo("Q2 review");
        assertThat(created.status()).isEqualTo("OPEN");
        assertThat(created.createdBy()).isEqualTo("admin-1");
        verify(systemLogsService).insert(eq("access_review"), eq("Access review Q2 review"),
                eq("create"), eq("success"), eq(currentUser), any(AccessReview.class));
    }

    @Test
    void createRejectsAnApplicationOfAnotherTenant() {
        when(appsService.get("app-1")).thenReturn(application("app-1", "inst-2"));

        assertThatThrownBy(() -> service.create(new GovernanceViews.AccessReviewRequest(
                "Q2 review", DUE_DATE, "app-1", null), currentUser))
                .isInstanceOfSatisfying(NotFoundException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("APPLICATION_NOT_FOUND"));
        verifyNoInteractions(accessReviewRepository);
        verifyNoInteractions(effectiveRoleQuery);
    }

    @Test
    void createRejectsARoleFromAnotherApplication() {
        when(appsService.get("app-1")).thenReturn(application("app-1", "inst-1"));
        when(rolesService.get("role-x", "inst-1")).thenReturn(role("role-x", "app-2"));

        assertThatThrownBy(() -> service.create(new GovernanceViews.AccessReviewRequest(
                "Q2 review", DUE_DATE, "app-1", List.of("role-x")), currentUser))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("ACCESS_REVIEW_ROLE_INVALID"));
        verifyNoInteractions(accessReviewRepository);
    }

    @Test
    void itemsPageThroughTheCurrentTenantAndCarryUserAndRoleNames() {
        when(accessReviewRepository.find("inst-1", "review-1")).thenReturn(openReview());
        when(accessReviewRepository.countItems("inst-1", "review-1")).thenReturn(1L);
        when(accessReviewRepository.items("inst-1", "review-1", 0, 20)).thenReturn(List.of(
                new AccessReviewItemRow("item-1", "review-1", "user-1", "sara", "Sara",
                        "role-a", "Payments", AccessReviewDecision.PENDING, null, null, null)));

        PageResult<GovernanceViews.AccessReviewItemView> page = service.items(
                "review-1", null, null, currentUser);

        assertThat(page.records()).isEqualTo(1);
        assertThat(page.rows()).containsExactly(new GovernanceViews.AccessReviewItemView(
                "item-1", "user-1", "sara", "Sara", "role-a", "Payments", "PENDING",
                null, null, null));
    }

    @Test
    void approveRecordsTheReviewerAndDecision() {
        when(accessReviewRepository.find("inst-1", "review-1")).thenReturn(openReview());
        when(accessReviewRepository.findItem("inst-1", "review-1", "item-1")).thenReturn(
                pendingItem());
        when(accessReviewRepository.decideItem("inst-1", "review-1", "item-1",
                AccessReviewDecision.APPROVE, "admin", NOW, null)).thenReturn(true);
        when(accessReviewRepository.findItemRow("inst-1", "review-1", "item-1")).thenReturn(
                new AccessReviewItemRow("item-1", "review-1", "user-1", "sara", "Sara",
                        "role-a", "Payments", AccessReviewDecision.APPROVE, "admin", NOW,
                        null));

        GovernanceViews.AccessReviewItemView view = service.decide("review-1", "item-1",
                new GovernanceViews.ReviewDecisionRequest("approve"), currentUser);

        assertThat(view.decision()).isEqualTo("APPROVE");
        assertThat(view.reviewer()).isEqualTo("admin");
        assertThat(view.decidedDate()).isEqualTo(NOW);
        verifyNoInteractions(effectiveRoleQuery);
        verify(systemLogsService).insert(eq("access_review_item"),
                eq("Access review item approved: item-1"), eq("approve"), eq("success"),
                eq(currentUser), any(AccessReviewItem.class));
    }

    @Test
    void revokeRemovesTheDirectRoleMembership() {
        when(accessReviewRepository.find("inst-1", "review-1")).thenReturn(openReview());
        when(accessReviewRepository.findItem("inst-1", "review-1", "item-1")).thenReturn(
                pendingItem());
        when(effectiveRoleQuery.removeDirectMember("inst-1", "user-1", "role-a"))
                .thenReturn(true);
        when(effectiveRoleQuery.grantSources("inst-1", "user-1", "role-a"))
                .thenReturn(List.of());
        when(accessReviewRepository.decideItem("inst-1", "review-1", "item-1",
                AccessReviewDecision.REVOKE, "admin", NOW,
                "Direct role membership was removed.")).thenReturn(true);
        when(accessReviewRepository.findItemRow("inst-1", "review-1", "item-1")).thenReturn(
                new AccessReviewItemRow("item-1", "review-1", "user-1", "sara", "Sara",
                        "role-a", "Payments", AccessReviewDecision.REVOKE, "admin", NOW,
                        "Direct role membership was removed."));

        GovernanceViews.AccessReviewItemView view = service.decide("review-1", "item-1",
                new GovernanceViews.ReviewDecisionRequest("revoke"), currentUser);

        assertThat(view.decision()).isEqualTo("REVOKE");
        assertThat(view.detail()).isEqualTo("Direct role membership was removed.");
        verify(effectiveRoleQuery).removeDirectMember("inst-1", "user-1", "role-a");
    }

    @Test
    void revokeOfAGroupGrantStaysPendingWithAManualExplanation() {
        when(accessReviewRepository.find("inst-1", "review-1")).thenReturn(openReview());
        when(accessReviewRepository.findItem("inst-1", "review-1", "item-1")).thenReturn(
                pendingItem());
        when(effectiveRoleQuery.removeDirectMember("inst-1", "user-1", "role-a"))
                .thenReturn(false);
        when(effectiveRoleQuery.grantSources("inst-1", "user-1", "role-a")).thenReturn(List.of(
                new RoleGrantSource(RoleGrantSource.GrantSourceType.GROUP, "group-1",
                        "Payments Team")));
        when(accessReviewRepository.decideItem(eq("inst-1"), eq("review-1"), eq("item-1"),
                eq(AccessReviewDecision.PENDING), eq("admin"), eq(NOW), anyString()))
                .thenReturn(true);
        when(accessReviewRepository.findItemRow("inst-1", "review-1", "item-1")).thenReturn(
                new AccessReviewItemRow("item-1", "review-1", "user-1", "sara", "Sara",
                        "role-a", "Payments", AccessReviewDecision.PENDING, "admin", NOW,
                        "Manual revoke required: the role is still granted through"
                                + " group 'Payments Team'."));

        GovernanceViews.AccessReviewItemView view = service.decide("review-1", "item-1",
                new GovernanceViews.ReviewDecisionRequest("revoke"), currentUser);

        ArgumentCaptor<String> detail = ArgumentCaptor.forClass(String.class);
        verify(accessReviewRepository).decideItem(eq("inst-1"), eq("review-1"), eq("item-1"),
                eq(AccessReviewDecision.PENDING), eq("admin"), eq(NOW), detail.capture());
        assertThat(detail.getValue())
                .contains("Manual revoke required")
                .contains("group 'Payments Team'");
        assertThat(view.decision()).isEqualTo("PENDING");
    }

    @Test
    void revokeWhenNoGrantRemainsMarksTheItemRevoked() {
        when(accessReviewRepository.find("inst-1", "review-1")).thenReturn(openReview());
        when(accessReviewRepository.findItem("inst-1", "review-1", "item-1")).thenReturn(
                pendingItem());
        when(effectiveRoleQuery.removeDirectMember("inst-1", "user-1", "role-a"))
                .thenReturn(false);
        when(effectiveRoleQuery.grantSources("inst-1", "user-1", "role-a"))
                .thenReturn(List.of());
        when(accessReviewRepository.decideItem("inst-1", "review-1", "item-1",
                AccessReviewDecision.REVOKE, "admin", NOW,
                "No active grant was found; the user no longer holds the role."))
                .thenReturn(true);
        when(accessReviewRepository.findItemRow("inst-1", "review-1", "item-1")).thenReturn(
                new AccessReviewItemRow("item-1", "review-1", "user-1", "sara", "Sara",
                        "role-a", "Payments", AccessReviewDecision.REVOKE, "admin", NOW,
                        "No active grant was found; the user no longer holds the role."));

        GovernanceViews.AccessReviewItemView view = service.decide("review-1", "item-1",
                new GovernanceViews.ReviewDecisionRequest("revoke"), currentUser);

        assertThat(view.decision()).isEqualTo("REVOKE");
        assertThat(view.detail()).contains("No active grant was found");
    }

    @Test
    void decideRejectsAClosedReview() {
        when(accessReviewRepository.find("inst-1", "review-1")).thenReturn(closedReview());

        assertThatThrownBy(() -> service.decide("review-1", "item-1",
                new GovernanceViews.ReviewDecisionRequest("approve"), currentUser))
                .isInstanceOfSatisfying(ConflictException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("ACCESS_REVIEW_CLOSED"));
        verifyNoInteractions(effectiveRoleQuery);
    }

    @Test
    void decideRejectsAnUnknownItem() {
        when(accessReviewRepository.find("inst-1", "review-1")).thenReturn(openReview());
        when(accessReviewRepository.findItem("inst-1", "review-1", "missing")).thenReturn(null);

        assertThatThrownBy(() -> service.decide("review-1", "missing",
                new GovernanceViews.ReviewDecisionRequest("approve"), currentUser))
                .isInstanceOfSatisfying(NotFoundException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("ACCESS_REVIEW_ITEM_NOT_FOUND"));
    }

    @Test
    void decideRejectsAPendingDecision() {
        when(accessReviewRepository.find("inst-1", "review-1")).thenReturn(openReview());

        assertThatThrownBy(() -> service.decide("review-1", "item-1",
                new GovernanceViews.ReviewDecisionRequest("pending"), currentUser))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("ACCESS_REVIEW_DECISION_INVALID"));
    }

    @Test
    void closeMarksTheReviewClosed() {
        AccessReview closed = closedReview();
        when(accessReviewRepository.find("inst-1", "review-1")).thenReturn(openReview(), closed);
        when(accessReviewRepository.close("inst-1", "review-1", NOW)).thenReturn(true);

        GovernanceViews.AccessReviewView view = service.close("review-1", currentUser);

        assertThat(view.status()).isEqualTo("CLOSED");
        assertThat(view.closedDate()).isEqualTo(NOW);
        verify(systemLogsService).insert(eq("access_review"),
                eq("Access review closed: Q2 review"), eq("update"), eq("success"),
                eq(currentUser), any(AccessReview.class));
    }

    @Test
    void closeRejectsAnAlreadyClosedReview() {
        when(accessReviewRepository.find("inst-1", "review-1")).thenReturn(closedReview());

        assertThatThrownBy(() -> service.close("review-1", currentUser))
                .isInstanceOfSatisfying(ConflictException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("ACCESS_REVIEW_CLOSED"));
        verify(accessReviewRepository, never()).close(any(), any(), any());
    }

    @Test
    void aReviewOfAnotherTenantIsNotFound() {
        when(accessReviewRepository.find("inst-1", "review-1")).thenReturn(null);

        assertThatThrownBy(() -> service.review("review-1", currentUser))
                .isInstanceOfSatisfying(NotFoundException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("ACCESS_REVIEW_NOT_FOUND"));
        verify(accessReviewRepository).find("inst-1", "review-1");
    }

    private static Apps application(String id, String instId) {
        Apps application = new Apps();
        application.setId(id);
        application.setInstId(instId);
        return application;
    }

    private static Roles role(String id, String appId) {
        Roles role = new Roles();
        role.setId(id);
        role.setAppId(appId);
        return role;
    }

    private static EffectiveRoleHolder holder(String userId, String username, String... roles) {
        return new EffectiveRoleHolder(userId, username, username, Set.of(roles));
    }

    private static AccessReview openReview() {
        return new AccessReview("review-1", "inst-1", "Q2 review", AccessReviewStatus.OPEN,
                DUE_DATE, "admin-1", NOW, null);
    }

    private static AccessReview closedReview() {
        return new AccessReview("review-1", "inst-1", "Q2 review", AccessReviewStatus.CLOSED,
                DUE_DATE, "admin-1", NOW, NOW);
    }

    private static AccessReviewItem pendingItem() {
        return new AccessReviewItem("item-1", "review-1", "user-1", "role-a",
                AccessReviewDecision.PENDING, null, null, null);
    }
}