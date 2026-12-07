package cn.tolim.brainid.mgpt.quickaction;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.mgpt.support.PageResult;
import cn.tolim.brainid.mgpt.support.PageWindow;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.time.Instant;
import java.util.List;

@Service
public class QuickActionApplicationService {

    private final QuickActionStore store;

    public QuickActionApplicationService(QuickActionStore store) {
        this.store = store;
    }

    public PageResult<QuickActionViews.QuickActionView> fetch(Integer page, Integer size,
                                                              UserInfo currentUser) {
        PageWindow window = PageWindow.of(page, size);
        String instId = currentUser.getInstId();
        String userId = currentUser.getId();
        List<QuickActionViews.QuickActionView> rows = store
                .page(instId, userId, window.size(), window.offset())
                .stream()
                .map(QuickActionApplicationService::view)
                .toList();
        long records = store.count(instId, userId);
        int totalPages = window.totalPages(records);
        return new PageResult<>(window.page(), totalPages, totalPages, records, rows);
    }

    @Transactional
    public QuickActionViews.QuickActionView create(QuickActionViews.QuickActionRequest request,
                                                   UserInfo currentUser) {
        String target = request.target().trim();
        validateTarget(request.type(), target);
        String instId = currentUser.getInstId();
        String userId = currentUser.getId();
        int sortIndex = store.maxSortIndex(instId, userId) + 1;
        QuickAction created = store.insert(new QuickAction(
                null,
                instId,
                userId,
                request.label().trim(),
                text(request.description()),
                text(request.icon()),
                target,
                request.type(),
                sortIndex,
                currentUser.getUsername(),
                Instant.now(),
                null,
                null));
        return view(created);
    }

    @Transactional
    public QuickActionViews.QuickActionView update(String id,
                                                   QuickActionViews.QuickActionRequest request,
                                                   UserInfo currentUser) {
        QuickAction existing = requireAction(id, currentUser);
        String target = request.target().trim();
        validateTarget(request.type(), target);
        QuickAction updated = new QuickAction(
                existing.id(),
                existing.instId(),
                existing.userId(),
                request.label().trim(),
                text(request.description()),
                text(request.icon()),
                target,
                request.type(),
                request.sortIndex() == null ? existing.sortIndex() : request.sortIndex(),
                existing.createdBy(),
                existing.createdDate(),
                currentUser.getUsername(),
                Instant.now());
        if (!store.update(updated)) {
            throw new NotFoundException("QUICK_ACTION_NOT_FOUND",
                    "Quick action was not found: " + id);
        }
        return view(updated);
    }

    @Transactional
    public void delete(String id, UserInfo currentUser) {
        if (!store.delete(id, currentUser.getInstId(), currentUser.getId())) {
            throw new NotFoundException("QUICK_ACTION_NOT_FOUND",
                    "Quick action was not found: " + id);
        }
    }

    private QuickAction requireAction(String id, UserInfo currentUser) {
        return store.find(id, currentUser.getInstId(), currentUser.getId())
                .orElseThrow(() -> new NotFoundException("QUICK_ACTION_NOT_FOUND",
                        "Quick action was not found: " + id));
    }

    private static void validateTarget(QuickActionType type, String target) {
        if (type == QuickActionType.INTERNAL) {
            if (!target.startsWith("/") || target.startsWith("//")) {
                throw new ValidationException("QUICK_ACTION_TARGET_INVALID",
                        "Internal quick action target must be an absolute console path");
            }
            return;
        }
        URI uri;
        try {
            uri = URI.create(target);
        } catch (IllegalArgumentException exception) {
            throw new ValidationException("QUICK_ACTION_TARGET_INVALID",
                    "External quick action target must be a valid URL", exception);
        }
        String scheme = uri.getScheme();
        if (uri.getHost() == null
                || (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme))) {
            throw new ValidationException("QUICK_ACTION_TARGET_INVALID",
                    "External quick action target must be an http(s) URL");
        }
    }

    private static String text(String value) {
        String trimmed = value == null ? null : value.trim();
        return trimmed == null || trimmed.isEmpty() ? null : trimmed;
    }

    private static QuickActionViews.QuickActionView view(QuickAction action) {
        return new QuickActionViews.QuickActionView(
                action.id(),
                action.label(),
                action.description(),
                action.icon(),
                action.target(),
                action.type(),
                action.sortIndex(),
                action.createdBy(),
                action.createdDate(),
                action.modifiedBy(),
                action.modifiedDate());
    }
}