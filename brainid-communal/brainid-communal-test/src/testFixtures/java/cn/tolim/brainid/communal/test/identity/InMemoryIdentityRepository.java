package cn.tolim.brainid.communal.test.identity;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.core.identity.external.ExternalIdentity;
import cn.tolim.brainid.core.identity.domain.Account;
import cn.tolim.brainid.core.identity.domain.AccountStatus;
import cn.tolim.brainid.core.identity.domain.IdentityBinding;
import cn.tolim.brainid.core.identity.domain.LoginName;
import cn.tolim.brainid.core.identity.domain.PasswordCredential;
import cn.tolim.brainid.core.identity.error.IdentityErrorCodes;
import cn.tolim.brainid.core.identity.repository.LocalIdentityRepository;

public final class InMemoryIdentityRepository implements LocalIdentityRepository {

    private final Map<Long, Account> accountsById = new HashMap<>();
    private final Map<String, Long> accountIdsByLoginName = new HashMap<>();
    private final Map<Long, PasswordCredential> credentialsByAccountId = new HashMap<>();
    private final Map<ExternalIdentity, IdentityBinding> bindingsByIdentity = new HashMap<>();

    private long nextAccountId = 1;
    private long nextBindingId = 1;

    public Account addAccount(String loginName, String displayName, AccountStatus status) {
        return addAccount(LoginName.of(loginName), displayName, status);
    }

    @Override
    public Optional<Account> findAccount(long id) {
        return Optional.ofNullable(accountsById.get(id));
    }

    @Override
    public Optional<Account> findAccountByLoginName(LoginName loginName) {
        Long accountId = accountIdsByLoginName.get(loginName.value());
        return accountId == null ? Optional.empty() : findAccount(accountId);
    }

    @Override
    public Optional<Account> findAccountByExternalIdentity(ExternalIdentity identity) {
        Objects.requireNonNull(identity, "identity must not be null");
        IdentityBinding binding = bindingsByIdentity.get(identity);
        return binding == null ? Optional.empty() : findAccount(binding.accountId());
    }

    @Override
    public Account createAccount(LoginName loginName, String displayName) {
        return addAccount(loginName, displayName, AccountStatus.ACTIVE);
    }

    @Override
    public Optional<PasswordCredential> findPasswordCredential(long accountId) {
        return Optional.ofNullable(credentialsByAccountId.get(accountId));
    }

    @Override
    public void setPasswordCredential(long accountId, String passwordHash) {
        if (passwordHash == null || passwordHash.isBlank()) {
            throw new IllegalArgumentException("passwordHash must not be blank");
        }
        requireAccount(accountId);
        PasswordCredential existing = credentialsByAccountId.get(accountId);
        Instant now = Instant.now();
        PasswordCredential credential = existing == null
                ? new PasswordCredential(accountId, passwordHash, now, now, 0)
                : new PasswordCredential(
                        accountId, passwordHash, existing.createdAt(), now, existing.version() + 1);
        credentialsByAccountId.put(accountId, credential);
    }

    @Override
    public IdentityBinding bindExternalIdentity(long accountId, ExternalIdentity identity) {
        Objects.requireNonNull(identity, "identity must not be null");
        requireAccount(accountId);
        if (bindingsByIdentity.containsKey(identity)) {
            throw new ConflictException(
                    IdentityErrorCodes.EXTERNAL_IDENTITY_TAKEN, "external identity is already bound");
        }
        Instant now = Instant.now();
        IdentityBinding binding = new IdentityBinding(nextBindingId++, accountId, identity, now, now, 0);
        bindingsByIdentity.put(identity, binding);
        return binding;
    }

    private Account addAccount(LoginName loginName, String displayName, AccountStatus status) {
        if (accountIdsByLoginName.containsKey(loginName.value())) {
            throw new ConflictException(IdentityErrorCodes.LOGIN_NAME_TAKEN, "login name is already taken");
        }
        long accountId = nextAccountId++;
        Instant now = Instant.now();
        Account account = new Account(
                accountId, loginName.value(), normalizeDisplayName(displayName), status, now, now, 0);
        accountsById.put(accountId, account);
        accountIdsByLoginName.put(loginName.value(), accountId);
        return account;
    }

    private void requireAccount(long accountId) {
        if (!accountsById.containsKey(accountId)) {
            throw new NotFoundException(IdentityErrorCodes.ACCOUNT_NOT_FOUND, "account not found: " + accountId);
        }
    }

    private static String normalizeDisplayName(String displayName) {
        if (displayName == null) {
            return null;
        }
        String normalized = displayName.strip();
        return normalized.isEmpty() ? null : normalized;
    }
}