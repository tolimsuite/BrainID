package cn.tolim.brainid.mgpt.session;

import cn.tolim.brainid.communal.authentication.core.session.policy.SessionPolicyProvider;
import cn.tolim.brainid.communal.authentication.core.session.policy.SessionPolicyRecord;
import cn.tolim.brainid.communal.authentication.core.session.policy.SessionPolicyStore;
import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.mgpt.support.PageResult;
import cn.tolim.brainid.mgpt.support.PageWindow;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class SessionPolicyApplicationService {

    private static final int DEFAULT_STATUS = 1;

    private final SessionPolicyStore policyStore;
    private final SessionPolicyProvider policyProvider;

    public SessionPolicyApplicationService(SessionPolicyStore policyStore,
                                           SessionPolicyProvider policyProvider) {
        this.policyStore = policyStore;
        this.policyProvider = policyProvider;
    }

    public PageResult<SessionViews.SessionPolicyView> list(Integer page, Integer size,
                                                           UserInfo currentUser) {
        PageWindow window = PageWindow.of(page, size);
        String instId = currentUser.getInstId();
        List<SessionViews.SessionPolicyView> rows = policyStore
                .page(instId, window.offset(), window.size())
                .stream()
                .map(SessionPolicyApplicationService::view)
                .toList();
        long records = policyStore.count(instId);
        int totalPages = window.totalPages(records);
        return new PageResult<>(window.page(), totalPages, totalPages, records, rows);
    }

    public SessionViews.SessionPolicyView create(SessionViews.SessionPolicyRequest request,
                                                 UserInfo currentUser) {
        requireOrderedTimeouts(request);
        String instId = currentUser.getInstId();
        if (policyStore.existsForInst(instId)) {
            throw new ConflictException("SESSION_POLICY_EXISTS",
                    "A session policy already exists for this institution");
        }
        SessionPolicyRecord created = policyStore.insert(instId, request.maxConcurrent(),
                request.idleTimeoutSeconds(), request.absoluteTimeoutSeconds(),
                status(request.status()), currentUser.getUsername());
        policyProvider.invalidate(instId);
        return view(created);
    }

    public SessionViews.SessionPolicyView update(String id,
                                                 SessionViews.SessionPolicyRequest request,
                                                 UserInfo currentUser) {
        requireOrderedTimeouts(request);
        String instId = currentUser.getInstId();
        boolean updated = policyStore.update(id, instId, request.maxConcurrent(),
                request.idleTimeoutSeconds(), request.absoluteTimeoutSeconds(),
                status(request.status()), currentUser.getUsername());
        if (!updated) {
            throw new NotFoundException("SESSION_POLICY_NOT_FOUND",
                    "Session policy was not found: " + id);
        }
        policyProvider.invalidate(instId);
        return view(policyStore.findById(id, instId)
                .orElseThrow(() -> new NotFoundException("SESSION_POLICY_NOT_FOUND",
                        "Session policy was not found: " + id)));
    }

    public void delete(String id, UserInfo currentUser) {
        String instId = currentUser.getInstId();
        if (!policyStore.delete(id, instId)) {
            throw new NotFoundException("SESSION_POLICY_NOT_FOUND",
                    "Session policy was not found: " + id);
        }
        policyProvider.invalidate(instId);
    }

    public SessionViews.SessionPolicySummary effective(UserInfo currentUser) {
        SessionPolicyProvider.Resolution resolution =
                policyProvider.resolve(currentUser.getInstId());
        return new SessionViews.SessionPolicySummary(
                resolution.policy().maxConcurrent(),
                resolution.policy().idleTimeoutSeconds(),
                resolution.policy().absoluteTimeoutSeconds(),
                resolution.stored());
    }

    private static void requireOrderedTimeouts(SessionViews.SessionPolicyRequest request) {
        if (request.idleTimeoutSeconds() > request.absoluteTimeoutSeconds()) {
            throw new ValidationException("SESSION_POLICY_TIMEOUT_ORDER",
                    "The idle timeout must not exceed the absolute timeout");
        }
    }

    private static int status(Integer value) {
        return value == null ? DEFAULT_STATUS : value;
    }

    private static SessionViews.SessionPolicyView view(SessionPolicyRecord policy) {
        return new SessionViews.SessionPolicyView(
                policy.id(),
                policy.maxConcurrent(),
                policy.idleTimeoutSeconds(),
                policy.absoluteTimeoutSeconds(),
                policy.status(),
                policy.createdBy(),
                policy.createdDate(),
                policy.modifiedBy(),
                policy.modifiedDate());
    }
}