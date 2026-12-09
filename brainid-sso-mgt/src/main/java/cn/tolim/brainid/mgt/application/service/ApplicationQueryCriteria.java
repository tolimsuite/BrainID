package cn.tolim.brainid.mgt.application.service;

import java.util.Locale;
import java.util.Set;

import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.core.text.Texts;
import cn.tolim.brainid.communal.web.error.WebErrorCodes;
import cn.tolim.brainid.mgt.application.persistence.ApplicationEntity;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;

final class ApplicationQueryCriteria {

    private static final Set<String> STATUSES = Set.of("active", "disabled");
    private static final Set<String> SORTS = Set.of("default", "latest", "earliest", "status", "visibility");
    private static final int MAX_PAGE_SIZE = 200;

    private ApplicationQueryCriteria() {
    }

    static ValidatedQuery validate(ApplicationAdminService.ApplicationListQuery query) {
        int page = query.page() == null ? 1 : query.page();
        int size = query.size() == null ? 20 : query.size();
        if (page < 1) {
            throw invalid("page must be at least 1");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw invalid("size must be between 1 and " + MAX_PAGE_SIZE);
        }
        Long id = null;
        if (query.id() != null && !query.id().isBlank()) {
            try {
                id = Long.parseLong(query.id().strip());
            } catch (NumberFormatException e) {
                throw invalid("id must be a number");
            }
        }
        String status = enumFilter(query.status(), STATUSES, "status");
        String visibility = query.visibility() == null ? null
                : query.visibility().strip().toLowerCase(Locale.ROOT);
        Boolean isPublic = null;
        if (visibility != null && !visibility.isBlank() && !"all".equals(visibility)) {
            isPublic = switch (visibility) {
                case "public" -> true;
                case "private" -> false;
                default -> throw invalid("visibility must be one of all, public, private");
            };
        }
        String push = query.push() == null ? null : query.push().strip().toLowerCase(Locale.ROOT);
        Boolean receivePush = null;
        if (push != null && !push.isBlank() && !"all".equals(push)) {
            receivePush = switch (push) {
                case "yes" -> true;
                case "no" -> false;
                default -> throw invalid("push must be one of all, yes, no");
            };
        }
        String sort = query.sort() == null || query.sort().isBlank()
                ? "default"
                : query.sort().strip().toLowerCase(Locale.ROOT);
        if (!SORTS.contains(sort)) {
            throw invalid("sort must be one of default, latest, earliest, status, visibility");
        }
        return new ValidatedQuery(
                id,
                Texts.blankToNull(query.clientId()),
                Texts.blankToNull(query.name()),
                status,
                isPublic,
                receivePush,
                sort,
                page,
                size);
    }

    static LambdaQueryWrapper<ApplicationEntity> wrapper(ValidatedQuery query) {
        LambdaQueryWrapper<ApplicationEntity> wrapper = Wrappers.lambdaQuery();
        if (query.id() != null) {
            wrapper.eq(ApplicationEntity::getId, query.id());
        }
        if (query.clientId() != null) {
            wrapper.like(ApplicationEntity::getClientId, query.clientId());
        }
        if (query.name() != null) {
            wrapper.like(ApplicationEntity::getName, query.name());
        }
        if (query.status() != null) {
            wrapper.eq(ApplicationEntity::getStatus, query.status());
        }
        if (query.isPublic() != null) {
            wrapper.eq(ApplicationEntity::getIsPublic, query.isPublic());
        }
        if (query.receivePush() != null) {
            wrapper.eq(ApplicationEntity::getReceivePush, query.receivePush());
        }
        switch (query.sort()) {
            case "latest" -> wrapper
                    .orderByDesc(ApplicationEntity::getCreatedAt)
                    .orderByDesc(ApplicationEntity::getId);
            case "earliest" -> wrapper
                    .orderByAsc(ApplicationEntity::getCreatedAt)
                    .orderByAsc(ApplicationEntity::getId);
            case "status" -> wrapper
                    .orderByAsc(ApplicationEntity::getStatus)
                    .orderByAsc(ApplicationEntity::getName);
            case "visibility" -> wrapper
                    .orderByDesc(ApplicationEntity::getIsPublic)
                    .orderByAsc(ApplicationEntity::getName);
            default -> wrapper.orderByAsc(ApplicationEntity::getName);
        }
        return wrapper;
    }

    private static String enumFilter(String raw, Set<String> allowed, String field) {
        if (raw == null || raw.isBlank() || "all".equalsIgnoreCase(raw.strip())) {
            return null;
        }
        String normalized = raw.strip().toLowerCase(Locale.ROOT);
        if (!allowed.contains(normalized)) {
            throw invalid(field + " must be one of all, " + String.join(", ", allowed));
        }
        return normalized;
    }

    private static ValidationException invalid(String message) {
        return new ValidationException(WebErrorCodes.INVALID_REQUEST, message);
    }

    record ValidatedQuery(
            Long id,
            String clientId,
            String name,
            String status,
            Boolean isPublic,
            Boolean receivePush,
            String sort,
            int page,
            int size) {
    }
}