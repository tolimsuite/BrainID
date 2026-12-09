package cn.tolim.brainid.mgt.user.service;

import java.io.IOException;
import java.io.Writer;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import cn.tolim.brainid.audit.event.AuditOutcome;
import cn.tolim.brainid.audit.service.AuditRecorder;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.core.page.PageResult;
import cn.tolim.brainid.communal.core.text.Texts;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.communal.web.error.WebErrorCodes;
import cn.tolim.brainid.core.authn.password.PasswordPolicy;
import cn.tolim.brainid.core.identity.domain.Account;
import cn.tolim.brainid.core.identity.domain.LoginName;
import cn.tolim.brainid.core.identity.repository.LocalAccountProvisioning;
import cn.tolim.brainid.core.identity.repository.LocalIdentityRepository;
import cn.tolim.brainid.core.session.login.LoginSessions;
import cn.tolim.brainid.mgt.organization.persistence.OrganizationMapper;
import cn.tolim.brainid.mgt.user.persistence.UserAdminMapper;
import cn.tolim.brainid.mgt.user.persistence.UserAdminMapper.UserAccountRow;
import cn.tolim.brainid.mgt.user.web.UserBindingView;
import cn.tolim.brainid.mgt.user.web.UserCreateRequest;
import cn.tolim.brainid.mgt.user.web.UserDeleteResult;
import cn.tolim.brainid.mgt.user.web.UserDetail;
import cn.tolim.brainid.mgt.user.web.UserLoginRecord;
import cn.tolim.brainid.mgt.user.web.UserPasswordRequest;
import cn.tolim.brainid.mgt.user.web.UserProfileUpdateRequest;
import cn.tolim.brainid.mgt.user.web.UserSessionsLogoutResult;
import cn.tolim.brainid.mgt.user.web.UserSummary;

public final class UserAdminService {

    private static final String TARGET_TYPE = "account";
    private static final int EXPORT_LIMIT = 10_000;
    private static final int RECENT_LOGIN_LIMIT = 20;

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

    public PageResult<UserSummary> list(UserListQuery query) {
        return page(query, false);
    }

    public PageResult<UserSummary> recycleList(UserListQuery query) {
        return page(query, true);
    }

    private PageResult<UserSummary> page(UserListQuery query, boolean deleted) {
        UserQueryCriteria.ValidatedQuery validated = UserQueryCriteria.validate(query);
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
        return new PageResult<>(
                rows.stream().map(row -> UserViews.summary(row, organizationNames)).toList(),
                validated.page(),
                validated.size(),
                total);
    }

    public UserDetail detail(long id) {
        UserAccountRow row = requireRow(id);
        Map<Long, List<String>> organizationNames = organizationNames(List.of(row));
        List<UserBindingView> bindings = users.findBindings(id).stream()
                .map(UserViews::binding)
                .toList();
        List<UserLoginRecord> recentLogins = users.findLoginRecords(id, RECENT_LOGIN_LIMIT).stream()
                .map(UserViews::loginRecord)
                .toList();
        UserSummary summary = UserViews.summary(row, organizationNames);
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
        UserQueryCriteria.ValidatedQuery validated = UserQueryCriteria.validate(query);
        List<UserAccountRow> rows = search(validated, EXPORT_LIMIT, 0, deleted);
        UserCsvExporter.write(rows, organizationNames(rows), writer);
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
        return UserViews.summary(row, organizationNames(List.of(row)));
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
            UserQueryCriteria.ValidatedQuery query, int limit, int offset, boolean deleted) {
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
        return UserOrganizationNames.byAccount(users, organizations, rows);
    }

    private static LoginName parseLoginName(String raw) {
        try {
            return LoginName.of(raw);
        } catch (IllegalArgumentException e) {
            throw new ValidationException(WebErrorCodes.INVALID_REQUEST, e.getMessage());
        }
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
}