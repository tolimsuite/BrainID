package cn.tolim.brainid.mgt.user.service;

import java.util.Locale;
import java.util.Set;

import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.core.text.Texts;
import cn.tolim.brainid.communal.web.error.WebErrorCodes;

final class UserQueryCriteria {

    private static final Set<String> STATUSES = Set.of("active", "disabled");
    private static final Set<String> SOURCES = Set.of("backend", "sync");
    private static final Set<String> SORTS = Set.of("recent_created", "recent_login", "login_count");
    private static final int MAX_PAGE_SIZE = 200;

    private UserQueryCriteria() {
    }

    static ValidatedQuery validate(UserAdminService.UserListQuery query) {
        int page = query.page() == null ? 1 : query.page();
        int size = query.size() == null ? 20 : query.size();
        if (page < 1) {
            throw invalid("page must be at least 1");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw invalid("size must be between 1 and " + MAX_PAGE_SIZE);
        }
        String status = filterValue(query.status(), STATUSES, "status");
        String source = filterValue(query.source(), SOURCES, "source");
        String sort = query.sort() == null || query.sort().isBlank()
                ? "recent_created"
                : query.sort().strip().toLowerCase(Locale.ROOT);
        if (!SORTS.contains(sort)) {
            throw invalid("sort must be one of recent_created, recent_login, login_count");
        }
        Long id = null;
        if (query.id() != null && !query.id().isBlank()) {
            try {
                id = Long.parseLong(query.id().strip());
            } catch (NumberFormatException e) {
                throw invalid("id must be a number");
            }
        }
        String name = Texts.blankToNull(query.name());
        String phone = Texts.blankToNull(query.phone());
        String email = Texts.blankToNull(query.email());
        String organization = Texts.blankToNull(query.organizationId());
        Long organizationId = null;
        boolean unassigned = false;
        boolean includeDescendants = false;
        if (organization != null && !"all".equals(organization)) {
            if ("none".equals(organization)) {
                unassigned = true;
            } else {
                try {
                    organizationId = Long.parseLong(organization);
                } catch (NumberFormatException e) {
                    throw invalid("organizationId must be a number, all or none");
                }
                includeDescendants = !"own".equals(
                        query.departmentScope() == null ? "" : query.departmentScope().strip());
            }
        }
        return new ValidatedQuery(
                id, name, phone, email, status, source, organizationId,
                includeDescendants, unassigned, sort, page, size);
    }

    private static String filterValue(String raw, Set<String> allowed, String field) {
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
            String name,
            String phone,
            String email,
            String status,
            String source,
            Long organizationId,
            boolean includeDescendants,
            boolean unassigned,
            String sort,
            int page,
            int size) {
    }
}