package cn.tolim.brainid.mgpt.governance;

import cn.tolim.brainid.communal.core.constant.auth.ConstsAct;
import cn.tolim.brainid.communal.core.constant.auth.ConstsActResult;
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
import cn.tolim.brainid.mgpt.support.PageWindow;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

@Service
public class AccessReviewApplicationService {

    private static final String REVIEW_TOPIC = "access_review";
    private static final String ITEM_TOPIC = "access_review_item";
    private static final String APPROVE_ACTION = "approve";
    private static final String REVOKE_ACTION = "revoke";

    private final AccessReviewRepository accessReviewRepository;
    private final EffectiveRoleQuery effectiveRoleQuery;
    private final RolesService rolesService;
    private final AppsService appsService;
    private final HistorySystemLogsService systemLogsService;
    private final Clock clock;

    public AccessReviewApplicationService(AccessReviewRepository accessReviewRepository,
                                          EffectiveRoleQuery effectiveRoleQuery,
                                          RolesService rolesService,
                                          AppsService appsService,
                                          HistorySystemLogsService systemLogsService,
                                          Clock clock) {
        this.accessReviewRepository = accessReviewRepository;
        this.effectiveRoleQuery = effectiveRoleQuery;
        this.rolesService = rolesService;
        this.appsService = appsService;
        this.systemLogsService = systemLogsService;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PageResult<GovernanceViews.AccessReviewView> reviews(Integer page, Integer size,
                                                                UserInfo currentUser) {
        PageWindow window = PageWindow.of(page, size);
        long records = accessReviewRepository.count(currentUser.getInstId());
        List<GovernanceViews.AccessReviewView> rows = accessReviewRepository
                .page(currentUser.getInstId(), window.offset(), window.size())
                .stream()
                .map(AccessReviewApplicationService::view)
                .toList();
        int totalPages = window.totalPages(records);
        return new PageResult<>(window.page(), totalPages, totalPages, records, rows);
    }

    @Transactional(readOnly = true)
    public GovernanceViews.AccessReviewView review(String id, UserInfo currentUser) {
        return view(requireReview(id, currentUser));
    }

    @Transactional(readOnly = true)
    public PageResult<GovernanceViews.AccessReviewItemView> items(String id, Integer page,
                                                                  Integer size,
                                                                  UserInfo currentUser) {
        AccessReview review = requireReview(id, currentUser);
        PageWindow window = PageWindow.of(page, size);
        long records = accessReviewRepository.countItems(currentUser.getInstId(), review.id());
        List<GovernanceViews.AccessReviewItemView> rows = accessReviewRepository
                .items(currentUser.getInstId(), review.id(), window.offset(), window.size())
                .stream()
                .map(AccessReviewApplicationService::itemView)
                .toList();
        int totalPages = window.totalPages(records);
        return new PageResult<>(window.page(), totalPages, totalPages, records, rows);
    }

    @Transactional
    public GovernanceViews.AccessReviewView create(GovernanceViews.AccessReviewRequest request,
                                                   UserInfo currentUser) {
        String instId = currentUser.getInstId();
        Apps app = appsService.get(request.appId());
        if (app == null || !instId.equals(app.getInstId())) {
            throw new NotFoundException("APPLICATION_NOT_FOUND",
                    "Application was not found: " + request.appId());
        }
        List<String> roleIds = request.roleIds() == null
                ? List.of()
                : request.roleIds().stream().distinct().toList();
        for (String roleId : roleIds) {
            requireRoleInApp(roleId, request.appId(), currentUser);
        }
        AccessReview review = accessReviewRepository.insert(new AccessReview(null, instId,
                request.name().trim(), AccessReviewStatus.OPEN, request.dueDate(),
                currentUser.getId(), clock.instant(), null));
        List<AccessReviewItem> items = new ArrayList<>();
        for (EffectiveRoleHolder holder
                : effectiveRoleQuery.holders(instId, request.appId(), roleIds)) {
            for (String roleId : holder.roleIds()) {
                items.add(new AccessReviewItem(null, review.id(), holder.userId(), roleId,
                        AccessReviewDecision.PENDING, null, null, null));
            }
        }
        accessReviewRepository.insertItems(review.id(), items);
        audit(REVIEW_TOPIC, ConstsAct.CREATE, "Access review " + review.name(), review,
                currentUser);
        return view(review);
    }

    @Transactional
    public GovernanceViews.AccessReviewItemView decide(String reviewId, String itemId,
                                                       GovernanceViews.ReviewDecisionRequest request,
                                                       UserInfo currentUser) {
        AccessReview review = requireReview(reviewId, currentUser);
        if (review.status() != AccessReviewStatus.OPEN) {
            throw new ConflictException("ACCESS_REVIEW_CLOSED",
                    "Access review is closed: " + reviewId);
        }
        AccessReviewDecision decision = decision(request.decision());
        AccessReviewItem item = accessReviewRepository.findItem(
                currentUser.getInstId(), reviewId, itemId);
        if (item == null) {
            throw new NotFoundException("ACCESS_REVIEW_ITEM_NOT_FOUND",
                    "Access review item was not found: " + itemId);
        }
        Instant decidedDate = clock.instant();
        String reviewer = currentUser.getUsername();
        if (decision == AccessReviewDecision.APPROVE) {
            requireItemUpdated(accessReviewRepository.decideItem(currentUser.getInstId(),
                    reviewId, itemId, AccessReviewDecision.APPROVE, reviewer, decidedDate, null),
                    itemId);
            audit(ITEM_TOPIC, APPROVE_ACTION, "Access review item approved: " + itemId,
                    item, currentUser);
        } else {
            revoke(item, reviewId, reviewer, decidedDate, currentUser);
        }
        return itemView(accessReviewRepository.findItemRow(
                currentUser.getInstId(), reviewId, itemId));
    }

    @Transactional
    public GovernanceViews.AccessReviewView close(String id, UserInfo currentUser) {
        AccessReview review = requireReview(id, currentUser);
        if (review.status() == AccessReviewStatus.CLOSED) {
            throw new ConflictException("ACCESS_REVIEW_CLOSED", "Access review is closed: " + id);
        }
        if (!accessReviewRepository.close(currentUser.getInstId(), id, clock.instant())) {
            throw new ConflictException("ACCESS_REVIEW_CLOSED", "Access review is closed: " + id);
        }
        AccessReview closed = accessReviewRepository.find(currentUser.getInstId(), id);
        audit(REVIEW_TOPIC, ConstsAct.UPDATE, "Access review closed: " + closed.name(), closed,
                currentUser);
        return view(closed);
    }

    private void revoke(AccessReviewItem item, String reviewId, String reviewer,
                        Instant decidedDate, UserInfo currentUser) {
        boolean removed = effectiveRoleQuery.removeDirectMember(
                currentUser.getInstId(), item.userId(), item.roleId());
        List<RoleGrantSource> sources = effectiveRoleQuery.grantSources(
                currentUser.getInstId(), item.userId(), item.roleId());
        AccessReviewDecision decision = AccessReviewDecision.REVOKE;
        String detail = "Direct role membership was removed.";
        if (!sources.isEmpty()) {
            // Group and inherited-role grants cannot be revoked per member, so the item stays open.
            decision = AccessReviewDecision.PENDING;
            detail = "Manual revoke required: the role is still granted through "
                    + describe(sources) + ".";
        } else if (!removed) {
            detail = "No active grant was found; the user no longer holds the role.";
        }
        requireItemUpdated(accessReviewRepository.decideItem(currentUser.getInstId(), reviewId,
                item.id(), decision, reviewer, decidedDate, detail), item.id());
        audit(ITEM_TOPIC, REVOKE_ACTION, "Access review item " + decision.name().toLowerCase(
                Locale.ROOT) + ": " + item.id(), item, currentUser);
    }

    private static String describe(List<RoleGrantSource> sources) {
        return sources.stream()
                .map(source -> (source.type() == RoleGrantSource.GrantSourceType.GROUP
                        ? "group " : "role ") + "'" + source.name() + "'")
                .collect(Collectors.joining(", "));
    }

    private AccessReview requireReview(String id, UserInfo currentUser) {
        AccessReview review = accessReviewRepository.find(currentUser.getInstId(), id);
        if (review == null) {
            throw new NotFoundException("ACCESS_REVIEW_NOT_FOUND",
                    "Access review was not found: " + id);
        }
        return review;
    }

    private void requireRoleInApp(String roleId, String appId, UserInfo currentUser) {
        Roles role = rolesService.get(roleId, currentUser.getInstId());
        if (role == null || !appId.equals(role.getAppId())) {
            throw new ValidationException("ACCESS_REVIEW_ROLE_INVALID",
                    "Role " + roleId + " does not belong to application " + appId);
        }
    }

    private static AccessReviewDecision decision(String value) {
        try {
            AccessReviewDecision decision = AccessReviewDecision.valueOf(
                    value.trim().toUpperCase(Locale.ROOT));
            if (decision == AccessReviewDecision.PENDING) {
                throw new IllegalArgumentException("PENDING is not a review decision");
            }
            return decision;
        } catch (IllegalArgumentException exception) {
            throw new ValidationException("ACCESS_REVIEW_DECISION_INVALID",
                    "Access review decision must be APPROVE or REVOKE but was " + value,
                    exception);
        }
    }

    private static void requireItemUpdated(boolean updated, String id) {
        if (!updated) {
            throw new NotFoundException("ACCESS_REVIEW_ITEM_NOT_FOUND",
                    "Access review item was not found: " + id);
        }
    }

    private void audit(String topic, String action, String message, Object entity,
                       UserInfo currentUser) {
        systemLogsService.insert(topic, message, action, ConstsActResult.SUCCESS, currentUser,
                entity);
    }

    private static GovernanceViews.AccessReviewView view(AccessReview review) {
        return new GovernanceViews.AccessReviewView(review.id(), review.name(),
                review.status().name(), review.dueDate(), review.createdBy(),
                review.createdDate(), review.closedDate());
    }

    private static GovernanceViews.AccessReviewItemView itemView(AccessReviewItemRow row) {
        return new GovernanceViews.AccessReviewItemView(row.id(), row.userId(), row.username(),
                row.displayName(), row.roleId(), row.roleName(), row.decision().name(),
                row.reviewer(), row.decidedDate(), row.detail());
    }
}