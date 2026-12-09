package cn.tolim.brainid.protocol.scim.service;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.core.identity.domain.Account;
import cn.tolim.brainid.core.identity.domain.AccountStatus;
import cn.tolim.brainid.core.identity.domain.LoginName;
import cn.tolim.brainid.core.identity.repository.AccountPage;
import cn.tolim.brainid.core.identity.repository.AccountSearch;
import cn.tolim.brainid.core.identity.repository.LocalAccountProvisioning;
import cn.tolim.brainid.protocol.scim.domain.ScimFilterOperator;
import cn.tolim.brainid.protocol.scim.domain.ScimPage;
import cn.tolim.brainid.protocol.scim.domain.ScimPageResult;
import cn.tolim.brainid.protocol.scim.domain.ScimPatchOp;
import cn.tolim.brainid.protocol.scim.domain.ScimPatchOperation;
import cn.tolim.brainid.protocol.scim.domain.ScimPatchValue;
import cn.tolim.brainid.protocol.scim.domain.ScimUser;
import cn.tolim.brainid.protocol.scim.domain.ScimUserDraft;
import cn.tolim.brainid.protocol.scim.domain.ScimUserFilter;
import cn.tolim.brainid.protocol.scim.error.ScimErrorCodes;
import cn.tolim.brainid.protocol.scim.error.ScimException;
import cn.tolim.brainid.protocol.scim.repository.ScimUserAttributeRepository;
import org.springframework.transaction.annotation.Transactional;

public final class ScimUserService {

    private final LocalAccountProvisioning accounts;
    private final ScimUserAttributeRepository attributes;

    public ScimUserService(LocalAccountProvisioning accounts, ScimUserAttributeRepository attributes) {
        this.accounts = accounts;
        this.attributes = attributes;
    }

    public ScimPageResult<ScimUser> list(Optional<ScimUserFilter> filter, ScimPage page) {
        Optional<AccountSearch> search = accountSearch(filter, page);
        if (search.isEmpty()) {
            return ScimPageResult.empty();
        }
        AccountPage found = accounts.searchAccounts(search.get());
        if (page.count() == 0) {
            // A zero count asks for the total only; the search still runs to obtain it.
            return new ScimPageResult<>(List.of(), found.total());
        }
        Map<Long, String> externalIds = attributes.findExternalIds(
                found.accounts().stream().map(Account::id).toList());
        return new ScimPageResult<>(
                found.accounts().stream()
                        .map(account -> toUser(account, externalIds.get(account.id())))
                        .toList(),
                found.total());
    }

    public ScimUser get(long accountId) {
        Account account = requireAccount(accountId);
        return toUser(account, attributes.findExternalId(accountId).orElse(null));
    }

    @Transactional
    public ScimUser create(ScimUserDraft draft) {
        LoginName loginName = loginName(draft.userName());
        String externalId = blankToNull(draft.externalId());
        Account account = accounts.createAccount(loginName, draft.displayName());
        if (Boolean.FALSE.equals(draft.active())) {
            account = accounts.updateStatus(account.id(), AccountStatus.DISABLED);
        }
        if (externalId != null) {
            attributes.save(account.id(), externalId);
        }
        return toUser(account, externalId);
    }

    @Transactional
    public ScimUser replace(long accountId, ScimUserDraft draft, Integer expectedVersion) {
        Account account = requireAccount(accountId);
        requireVersion(account.version(), expectedVersion);
        requireUserName(account, draft.userName());
        String displayName = blankToNull(draft.displayName());
        Account updated = account;
        if (!Objects.equals(displayName, account.displayName())) {
            updated = accounts.updateProfile(accountId, displayName);
        }
        boolean active = !Boolean.FALSE.equals(draft.active());
        if (active != (updated.status() == AccountStatus.ACTIVE)) {
            updated = accounts.updateStatus(accountId, active ? AccountStatus.ACTIVE : AccountStatus.DISABLED);
        }
        String externalId = blankToNull(draft.externalId());
        writeExternalId(accountId, externalId);
        return toUser(updated, externalId);
    }

    @Transactional
    public ScimUser patch(long accountId, List<ScimPatchOperation> operations, Integer expectedVersion) {
        Account account = requireAccount(accountId);
        requireVersion(account.version(), expectedVersion);
        String currentExternalId = attributes.findExternalId(accountId).orElse(null);
        UserChanges changes = new UserChanges(
                account.displayName(), account.status() == AccountStatus.ACTIVE, currentExternalId);
        for (ScimPatchOperation operation : operations) {
            changes.apply(operation, account.loginName());
        }
        Account updated = account;
        if (!Objects.equals(changes.displayName, account.displayName())) {
            updated = accounts.updateProfile(accountId, changes.displayName);
        }
        if (changes.active != (updated.status() == AccountStatus.ACTIVE)) {
            updated = accounts.updateStatus(
                    accountId, changes.active ? AccountStatus.ACTIVE : AccountStatus.DISABLED);
        }
        if (!Objects.equals(changes.externalId, currentExternalId)) {
            writeExternalId(accountId, changes.externalId);
        }
        return toUser(updated, changes.externalId);
    }

    @Transactional
    public void delete(long accountId, Integer expectedVersion) {
        Account account = requireAccount(accountId);
        requireVersion(account.version(), expectedVersion);
        if (account.status() != AccountStatus.DISABLED) {
            accounts.updateStatus(accountId, AccountStatus.DISABLED);
        }
    }

    private Optional<AccountSearch> accountSearch(Optional<ScimUserFilter> filter, ScimPage page) {
        int limit = Math.max(page.count(), 1);
        if (filter.isEmpty()) {
            return Optional.of(AccountSearch.of(List.of(), page.offset(), limit));
        }
        ScimUserFilter userFilter = filter.get();
        return switch (userFilter.attribute()) {
            case ID -> Optional.of(new AccountSearch(
                    List.of(matchingAccountId(userFilter.value())), null, null, null, null,
                    page.offset(), limit));
            case USER_NAME -> Optional.of(new AccountSearch(
                    List.of(), filterLoginName(userFilter.value()), null, null, null,
                    page.offset(), limit));
            case DISPLAY_NAME -> Optional.of(new AccountSearch(
                    List.of(), null,
                    userFilter.operator() == ScimFilterOperator.EQ
                            ? userFilter.value()
                            : null,
                    userFilter.operator() == ScimFilterOperator.EQ
                            ? null
                            : userFilter.value(),
                    null, page.offset(), limit));
            case ACTIVE -> Optional.of(new AccountSearch(
                    List.of(), null, null, null,
                    Boolean.parseBoolean(userFilter.value()) ? AccountStatus.ACTIVE : AccountStatus.DISABLED,
                    page.offset(), limit));
            case EXTERNAL_ID -> attributes.findAccountIdByExternalId(userFilter.value())
                    .map(matched -> new AccountSearch(
                            List.of(matched), null, null, null, null, page.offset(), limit));
        };
    }

    private static long matchingAccountId(String rawId) {
        try {
            return Long.parseLong(rawId.strip());
        } catch (NumberFormatException e) {
            throw ScimException.invalidFilter("id filter value is not a valid user id: " + rawId);
        }
    }

    private Account requireAccount(long accountId) {
        return accounts.findAccount(accountId).orElseThrow(() -> userNotFound(accountId));
    }

    private void writeExternalId(long accountId, String externalId) {
        if (externalId == null) {
            attributes.remove(accountId);
            return;
        }
        attributes.save(accountId, externalId);
    }

    private static void requireUserName(Account account, String userName) {
        LoginName requested = loginName(userName);
        if (!requested.value().equals(account.loginName())) {
            throw ScimException.mutability("userName cannot be changed through SCIM");
        }
    }

    private static LoginName loginName(String raw) {
        try {
            return LoginName.of(raw);
        } catch (IllegalArgumentException e) {
            throw ScimException.invalidValue("userName is invalid: " + e.getMessage());
        }
    }

    private static String filterLoginName(String raw) {
        try {
            return LoginName.of(raw).value();
        } catch (IllegalArgumentException e) {
            throw ScimException.invalidFilter("userName filter value is not a valid login name");
        }
    }

    private static void requireVersion(int currentVersion, Integer expectedVersion) {
        if (expectedVersion != null && expectedVersion.intValue() != currentVersion) {
            throw ScimException.preconditionFailed(
                    "If-Match version " + expectedVersion + " does not match the current version " + currentVersion);
        }
    }

    private static NotFoundException userNotFound(long accountId) {
        return new NotFoundException(ScimErrorCodes.USER_NOT_FOUND, "user not found: " + accountId);
    }

    private static String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String normalized = value.strip();
        return normalized.isEmpty() ? null : normalized;
    }

    private static ScimUser toUser(Account account, String externalId) {
        return new ScimUser(
                account.id(),
                account.loginName(),
                account.displayName(),
                account.status() == AccountStatus.ACTIVE,
                externalId,
                account.version(),
                account.createdAt(),
                account.updatedAt());
    }

    private static final class UserChanges {

        private String displayName;
        private boolean active;
        private String externalId;

        private UserChanges(String displayName, boolean active, String externalId) {
            this.displayName = displayName;
            this.active = active;
            this.externalId = externalId;
        }

        private void apply(ScimPatchOperation operation, String currentLoginName) {
            switch (operation.target()) {
                case USER_NAME -> applyUserName(operation, currentLoginName);
                case DISPLAY_NAME -> displayName = operation.op() == ScimPatchOp.REMOVE
                        ? null
                        : blankToNull(text(operation));
                case ACTIVE -> applyActive(operation);
                case EXTERNAL_ID -> externalId = operation.op() == ScimPatchOp.REMOVE
                        ? null
                        : blankToNull(text(operation));
            }
        }

        private void applyUserName(ScimPatchOperation operation, String currentLoginName) {
            if (operation.op() == ScimPatchOp.REMOVE || !currentLoginName.equals(text(operation))) {
                throw ScimException.mutability("userName cannot be changed through SCIM");
            }
        }

        private void applyActive(ScimPatchOperation operation) {
            if (operation.op() == ScimPatchOp.REMOVE) {
                throw ScimException.mutability("active cannot be removed; set it to false instead");
            }
            if (!(operation.value() instanceof ScimPatchValue.BooleanValue booleanValue)) {
                throw ScimException.invalidValue("active requires a boolean value");
            }
            active = booleanValue.value();
        }

        private static String text(ScimPatchOperation operation) {
            if (!(operation.value() instanceof ScimPatchValue.TextValue textValue)) {
                throw ScimException.invalidValue(
                        operation.target().pathName() + " requires a string value");
            }
            return textValue.text();
        }
    }
}