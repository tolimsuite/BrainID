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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

@Service
public class UserMergeApplicationService {

    private static final String EVENT_TYPE = "USER_MERGED";

    private static final String AGGREGATE = "user";

    private final UserInfoService userInfoService;
    private final ConsoleScopeGuard scopeGuard;
    private final UserMergeRepository userMergeRepository;
    private final UserCommandService userCommandService;
    private final ActorResolver actorResolver;
    private final AuditEventPublisher auditEventPublisher;

    public UserMergeApplicationService(UserInfoService userInfoService,
                                       ConsoleScopeGuard scopeGuard,
                                       UserMergeRepository userMergeRepository,
                                       UserCommandService userCommandService,
                                       ActorResolver actorResolver,
                                       AuditEventPublisher auditEventPublisher) {
        this.userInfoService = userInfoService;
        this.scopeGuard = scopeGuard;
        this.userMergeRepository = userMergeRepository;
        this.userCommandService = userCommandService;
        this.actorResolver = actorResolver;
        this.auditEventPublisher = auditEventPublisher;
    }

    @Transactional
    public UserMergeView merge(String targetUserId, UserMergeRequest request,
                               UserInfo currentUser) {
        String sourceUserId = request.sourceUserId();
        if (targetUserId.equals(sourceUserId)) {
            throw new ValidationException("USER_MERGE_SAME_USER",
                    "A user cannot be merged into itself");
        }
        UserInfo target = requireUser(targetUserId, currentUser);
        UserInfo source = requireUser(sourceUserId, currentUser);
        if (target.getStatus() != ConstsStatus.ACTIVE) {
            throw new ConflictException("USER_MERGE_TARGET_INACTIVE",
                    "The target user is not active: " + targetUserId);
        }
        if (source.getStatus() == ConstsStatus.DELETE) {
            throw new ConflictException("USER_MERGE_SOURCE_DELETED",
                    "The source user is already deleted: " + sourceUserId);
        }
        String instId = currentUser.getInstId();
        UserMergeResult result = userMergeRepository.merge(
                instId, source.getId(), target.getId(), target.getUsername());
        Actor actor = actorResolver.resolve();
        userCommandService.updateStatus(instId, source, ConstsStatus.DELETE, actor);
        Map<String, Object> payload = Map.of(
                "sourceUserId", source.getId(),
                "socialProviderConflicts", result.socialProviderConflicts(),
                "socialBindingsMoved", result.socialBindingsMoved(),
                "passkeysMoved", result.passkeysMoved(),
                "roleMembershipsMoved", result.roleMembershipsMoved(),
                "roleMembershipConflicts", result.roleMembershipConflicts(),
                "groupMembershipsMoved", result.groupMembershipsMoved(),
                "groupMembershipConflicts", result.groupMembershipConflicts(),
                "tagsMoved", result.tagsMoved(),
                "tagConflicts", result.tagConflicts());
        auditEventPublisher.publish(instId, target.getOrgId(), currentUser.getId(),
                currentUser.getUsername(), EVENT_TYPE, AGGREGATE, target.getId(), payload);
        return view(target.getId(), source.getId(), result);
    }

    private UserInfo requireUser(String userId, UserInfo currentUser) {
        UserInfo user = userInfoService.get(userId, currentUser.getInstId());
        if (user == null) {
            throw new NotFoundException("USER_NOT_FOUND", "User was not found: " + userId);
        }
        scopeGuard.requireUserScope(currentUser, user);
        return user;
    }

    private static UserMergeView view(String targetUserId, String sourceUserId,
                                      UserMergeResult result) {
        return new UserMergeView(
                targetUserId,
                sourceUserId,
                result.socialProviderConflicts(),
                result.socialBindingsMoved(),
                result.passkeysMoved(),
                result.roleMembershipsMoved(),
                result.roleMembershipConflicts(),
                result.groupMembershipsMoved(),
                result.groupMembershipConflicts(),
                result.tagsMoved(),
                result.tagConflicts());
    }
}