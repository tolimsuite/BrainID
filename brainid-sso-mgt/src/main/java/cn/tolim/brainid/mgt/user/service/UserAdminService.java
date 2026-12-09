package cn.tolim.brainid.mgt.user.service;

import java.io.IOException;
import java.io.Writer;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import cn.tolim.brainid.audit.event.AuditOutcome;
import cn.tolim.brainid.audit.service.AuditRecorder;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.communal.web.error.WebErrorCodes;
import cn.tolim.brainid.core.authn.password.PasswordPolicy;
import cn.tolim.brainid.core.identity.domain.Account;
import cn.tolim.brainid.core.identity.domain.LoginName;
import cn.tolim.brainid.core.identity.repository.LocalAccountProvisioning;
import cn.tolim.brainid.core.identity.repository.LocalIdentityRepository;
import cn.tolim.brainid.core.session.login.LoginSessions;
import cn.tolim.brainid.mgt.organization.persistence.OrganizationEntity;
import cn.tolim.brainid.mgt.organization.persistence.OrganizationMapper;
import cn.tolim.brainid.mgt.user.persistence.UserAdminMapper;
import cn.tolim.brainid.mgt.user.persistence.UserAdminMapper.UserAccountRow;
import cn.tolim.brainid.mgt.user.persistence.UserAdminMapper.UserBindingRow;
import cn.tolim.brainid.mgt.user.persistence.UserAdminMapper.UserLoginRow;
import cn.tolim.brainid.mgt.user.persistence.UserAdminMapper.UserOrganizationRow;
import cn.tolim.brainid.mgt.user.web.UserBindingView;
import cn.tolim.brainid.mgt.user.web.UserCreateRequest;
import cn.tolim.brainid.mgt.user.web.UserDeleteResult;
import cn.tolim.brainid.mgt.user.web.UserDetail;
import cn.tolim.brainid.mgt.user.web.UserLoginRecord;
import cn.tolim.brainid.mgt.user.web.UserPageResponse;
import cn.tolim.brainid.mgt.user.web.UserPasswordRequest;
import cn.tolim.brainid.mgt.user.web.UserProfileUpdateRequest;
import cn.tolim.brainid.mgt.user.web.UserSessionsLogoutResult;
import cn.tolim.brainid.mgt.user.web.UserSummary;

public final class UserAdminService {

    private static final String TARGET_TYPE = "account";
    private static final Set<String> STATUSES = Set.of("active", "disabled");
    private static final Set<String> SOURCES = Set.of("backend", "sync");
    private static final Set<String> SORTS = Set.of("recent_created", "recent_login", "login_count");
    private static final int MAX_PAGE_SIZE = 200;
    private static final int EXPORT_LIMIT = 10_000;
    private static final int RECENT_LOGIN_LIMIT = 20;
    private static final DateTimeFormatter CSV_TIME = DateTimeFormatter
            .ofPattern("yyyy-MM-dd HH:mm:ss")
            .withZone(ZoneId.systemDefault());

    private final UserAdminMapper users;
    private final OrganizationMapper organizations;
    private final LocalIdentityRepository identities;
    private final LocalAccountProvisioning accounts;
    private final PasswordPolicy passwordPolicy;
    private final CryptoFacade crypto;
    private final LoginSessions sessions;
    private final AuditRecorder audit;

    public UserAdminService(
            UserAdminMapper users,
            OrganizationMapper organizations,
            LocalIdentityRepository identities,
            LocalAccountProvisioning accounts,
            PasswordPolicy passwordPolicy,
            CryptoFacade crypto,
            LoginSessions sessions,
            AuditRecorder audit) {
        this.users = users;
        this.organizations = organizations;
        this.identities = identities;
        this.accounts = accounts;
        this.passwordPolicy = passwordPolicy;
        this.crypto = crypto;
        this.sessions = sessions;
        this.audit = audit;
    }

    public UserPageResponse list(UserListQuery query) {
        return page(query, false);
    }

    public UserPageResponse recycleList(UserListQuery query) {
        return page(query, true);
    }

    private UserPageResponse page(UserListQuery query, boolean deleted) {
        ValidatedQuery validated = validate(query);
        int offset = (validated.page() - 1) * validated.size();
        List<UserAccountRow> rows = search(validated, validated.size(), offset, deleted);
        long total = users.countUsers(
                validated.id(),
                validated.name(),
                validated.phone(),
                validated.email(),
                validated.status(),
                validated.source(),
                validated.organizationId(),
                validated.includeDescendants(),
                validated.unassigned(),
                deleted);
        Map<Long, List<String>> organizationNames = organizationNames(rows);
        return new UserPageResponse(
                total,
                validated.page(),
                validated.size(),
                rows.stream().map(row -> toSummary(row, organizationNames)).toList());
    }

    public UserDetail detail(long id) {
        UserAccountRow row = requireRow(id);
        Map<Long, List<String>> organizationNames = organizationNames(List.of(row));
        List<UserBindingView> bindings = users.findBindings(id).stream()
                .map(UserAdminService::toBinding)
                .toList();
        List<UserLoginRecord> recentLogins = users.findLoginRecords(id, RECENT_LOGIN_LIMIT).stream()
                .map(UserAdminService::toLoginRecord)
                .toList();
        UserSummary summary = toSummary(row, organizationNames);
        return new UserDetail(
                summary.id(),
                summary.loginName(),
                summary.displayName(),
                summary.status(),
                summary.source(),
                summary.phone(),
                summary.email(),
                summary.organizations(),
                summary.createdAt(),
                summary.lastLoginAt(),
                summary.loginCount(),
                bindings,
                recentLogins);
    }

    public UserSummary create(UserCreateRequest request) {
        LoginName loginName = parseLoginName(request.loginName());
        passwordPolicy.validate(request.password());
        Account account = identities.createAccount(loginName, request.displayName().strip());
        identities.setPasswordCredential(account.id(), crypto.passwordHasher().hash(request.password()));
        audit.record("USER_CREATED", AuditOutcome.SUCCESS, TARGET_TYPE, Long.toString(account.id()),
                Map.of("source", "backend"));
        return summaryById(account.id());
    }

    public UserSummary updateProfile(long id, UserProfileUpdateRequest request) {
        accounts.updateProfile(id, request.displayName().strip());
        audit.record("USER_PROFILE_UPDATED", AuditOutcome.SUCCESS, TARGET_TYPE, Long.toString(id), Map.of());
        return summaryById(id);
    }

    public void resetPassword(long id, UserPasswordRequest request) {
        passwordPolicy.validate(request.password());
        identities.setPasswordCredential(id, crypto.passwordHasher().hash(request.password()));
        sessions.logoutAll(Long.toString(id));
        audit.record("USER_PASSWORD_RESET", AuditOutcome.SUCCESS, TARGET_TYPE, Long.toString(id), Map.of());
    }

    public UserDeleteResult delete(List<Long> ids) {
        long deleted = 0;
        for (Long id : ids.stream().distinct().toList()) {
            if (users.markDeleted(id) == 1) {
                sessions.logoutAll(Long.toString(id));
                deleted++;
            }
        }
        audit.record("USER_DELETED", AuditOutcome.SUCCESS, TARGET_TYPE,
                ids.stream().map(String::valueOf).collect(Collectors.joining(",")),
                Map.of("requested", (long) ids.size(), "deleted", deleted));
        return new UserDeleteResult(deleted);
    }

    public UserSessionsLogoutResult logoutSessions(List<Long> ids) {
        long accounts = 0;
        for (Long id : ids.stream().distinct().toList()) {
            sessions.logoutAll(Long.toString(id));
            accounts++;
        }
        audit.record("USER_SESSIONS_LOGGED_OUT", AuditOutcome.SUCCESS, TARGET_TYPE,
                ids.stream().map(String::valueOf).collect(Collectors.joining(",")),
                Map.of("accounts", accounts));
        return new UserSessionsLogoutResult(accounts);
    }

    public UserSessionsLogoutResult logoutAll() {
        List<Long> accountIds = users.findActiveAccountIds();
        for (Long id : accountIds) {
            sessions.logoutAll(Long.toString(id));
        }
        audit.record("USER_ALL_SESSIONS_LOGGED_OUT", AuditOutcome.SUCCESS, TARGET_TYPE, "all",
                Map.of("accounts", (long) accountIds.size()));
        return new UserSessionsLogoutResult(accountIds.size());
    }

    public void writeCsv(UserListQuery query, Writer writer) throws IOException {
        writeCsv(query, false, writer);
    }

    public void writeRecycleCsv(UserListQuery query, Writer writer) throws IOException {
        writeCsv(query, true, writer);
    }

    private void writeCsv(UserListQuery query, boolean deleted, Writer writer) throws IOException {
        ValidatedQuery validated = validate(query);
        List<UserAccountRow> rows = search(validated, EXPORT_LIMIT, 0, deleted);
        Map<Long, List<String>> organizationNames = organizationNames(rows);
        writer.write("用户ID,登录名,用户名称,账号来源,手机号码,用户邮箱,所属组织,状态,创建时间,最近登录,登录次数\n");
        for (UserAccountRow row : rows) {
            writer.write(String.join(",",
                    cell(Long.toString(row.id())),
                    cell(row.loginName()),
                    cell(row.displayName()),
                    cell(sourceLabel(row.source())),
                    cell(row.phone()),
                    cell(row.email()),
                    cell(String.join(" / ", organizationNames.getOrDefault(row.id(), List.of()))),
                    cell(statusLabel(row.status())),
                    cell(row.createdAt() == null ? "" : CSV_TIME.format(row.createdAt())),
                    cell(row.lastLoginAt() == null ? "" : CSV_TIME.format(row.lastLoginAt())),
                    cell(Long.toString(row.loginCount() == null ? 0 : row.loginCount()))));
            writer.write('\n');
        }
    }

    public UserDeleteResult restore(List<Long> ids) {
        long restored = 0;
        for (Long id : ids.stream().distinct().toList()) {
            restored += users.restoreDeleted(id);
        }
        audit.record("USER_RESTORED", AuditOutcome.SUCCESS, TARGET_TYPE,
                ids.stream().map(String::valueOf).collect(Collectors.joining(",")),
                Map.of("requested", (long) ids.size(), "restored", restored));
        return new UserDeleteResult(restored);
    }

    public UserDeleteResult purge(List<Long> ids) {
        long purged = 0;
        for (Long id : ids.stream().distinct().toList()) {
            purged += users.purgeDeleted(id);
        }
        audit.record("USER_PURGED", AuditOutcome.SUCCESS, TARGET_TYPE,
                ids.stream().map(String::valueOf).collect(Collectors.joining(",")),
                Map.of("requested", (long) ids.size(), "purged", purged));
        return new UserDeleteResult(purged);
    }

    private UserSummary summaryById(long id) {
        UserAccountRow row = requireRow(id);
        return toSummary(row, organizationNames(List.of(row)));
    }

    private UserAccountRow requireRow(long id) {
        List<UserAccountRow> rows = users.searchUsers(
                id, null, null, null, null, null, null, false, false, null, "recent_created", 1, 0);
        if (rows.isEmpty()) {
            throw new NotFoundException("USER_NOT_FOUND", "user not found: " + id);
        }
        return rows.getFirst();
    }

    private List<UserAccountRow> search(
            ValidatedQuery query, int limit, int offset, boolean deleted) {
        return users.searchUsers(
                query.id(),
                query.name(),
                query.phone(),
                query.email(),
                query.status(),
                query.source(),
                query.organizationId(),
                query.includeDescendants(),
                query.unassigned(),
                deleted,
                query.sort(),
                limit,
                offset);
    }

    private Map<Long, List<String>> organizationNames(List<UserAccountRow> rows) {
        if (rows.isEmpty()) {
            return Map.of();
        }
        Map<Long, String> paths = organizationPaths();
        List<Long> accountIds = rows.stream().map(UserAccountRow::id).toList();
        Map<Long, List<String>> result = new HashMap<>();
        for (UserOrganizationRow row : users.findUserOrganizations(accountIds)) {
            String path = paths.get(row.organizationId());
            if (path != null) {
                result.computeIfAbsent(row.accountId(), key -> new ArrayList<>()).add(path);
            }
        }
        result.values().forEach(pathsOfAccount -> pathsOfAccount.sort(String::compareTo));
        return result;
    }

    private Map<Long, String> organizationPaths() {
        List<OrganizationEntity> all = organizations.selectList(null);
        Map<Long, OrganizationEntity> byId = new HashMap<>();
        for (OrganizationEntity entity : all) {
            byId.put(entity.getId(), entity);
        }
        Map<Long, String> paths = new HashMap<>();
        for (OrganizationEntity entity : all) {
            Deque<String> names = new ArrayDeque<>();
            Set<Long> seen = new java.util.HashSet<>();
            for (OrganizationEntity cursor = entity; cursor != null && seen.add(cursor.getId()); ) {
                names.addFirst(cursor.getName());
                cursor = cursor.getParentId() == null ? null : byId.get(cursor.getParentId());
            }
            paths.put(entity.getId(), String.join(" > ", names));
        }
        return paths;
    }

    private static UserSummary toSummary(UserAccountRow row, Map<Long, List<String>> organizationNames) {
        return new UserSummary(
                row.id(),
                row.loginName(),
                row.displayName(),
                row.status(),
                row.source(),
                row.phone(),
                row.email(),
                organizationNames.getOrDefault(row.id(), List.of()),
                row.createdAt(),
                row.lastLoginAt(),
                row.loginCount() == null ? 0 : row.loginCount());
    }

    private static UserBindingView toBinding(UserBindingRow row) {
        return new UserBindingView(row.provider(), row.externalId());
    }

    private static UserLoginRecord toLoginRecord(UserLoginRow row) {
        return new UserLoginRecord(
                row.occurredAt(), row.eventCode(), row.method(), row.channel(), row.provider());
    }

    private ValidatedQuery validate(UserListQuery query) {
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
        String name = normalize(query.name());
        String phone = normalize(query.phone());
        String email = normalize(query.email());
        String organization = normalize(query.organizationId());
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

    private static LoginName parseLoginName(String raw) {
        try {
            return LoginName.of(raw);
        } catch (IllegalArgumentException e) {
            throw new ValidationException(WebErrorCodes.INVALID_REQUEST, e.getMessage());
        }
    }

    private static String normalize(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private static String statusLabel(String status) {
        return "active".equals(status) ? "正常" : "禁用";
    }

    private static String sourceLabel(String source) {
        return "sync".equals(source) ? "用户同步" : "后台添加";
    }

    private static String cell(String value) {
        String text = value == null ? "" : value;
        if (!text.isEmpty() && "=+-@\t\r".indexOf(text.charAt(0)) >= 0) {
            text = "'" + text;
        }
        if (text.contains(",") || text.contains("\"") || text.contains("\n") || text.contains("\r")) {
            return '"' + text.replace("\"", "\"\"") + '"';
        }
        return text;
    }

    private static ValidationException invalid(String message) {
        return new ValidationException(WebErrorCodes.INVALID_REQUEST, message);
    }

    public record UserListQuery(
            String id,
            String name,
            String phone,
            String email,
            String status,
            String source,
            String organizationId,
            String departmentScope,
            String sort,
            Integer page,
            Integer size) {
    }

    private record ValidatedQuery(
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