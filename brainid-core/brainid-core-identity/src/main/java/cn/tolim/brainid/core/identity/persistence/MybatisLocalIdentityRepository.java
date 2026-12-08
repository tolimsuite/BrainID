package cn.tolim.brainid.core.identity.persistence;

import java.sql.SQLException;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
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
import cn.tolim.brainid.core.identity.repository.AccountPage;
import cn.tolim.brainid.core.identity.repository.AccountSearch;
import cn.tolim.brainid.core.identity.repository.LocalAccountProvisioning;
import cn.tolim.brainid.core.identity.repository.LocalIdentityRepository;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.incrementer.IdentifierGenerator;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.apache.ibatis.exceptions.PersistenceException;
import org.springframework.dao.DuplicateKeyException;

public final class MybatisLocalIdentityRepository implements LocalIdentityRepository, LocalAccountProvisioning {

    private static final String PASSWORD_CREDENTIAL_TYPE = "password";

    private final AccountMapper accounts;
    private final PasswordCredentialMapper credentials;
    private final IdentityBindingMapper bindings;
    private final IdentifierGenerator identifierGenerator;

    public MybatisLocalIdentityRepository(
            AccountMapper accounts,
            PasswordCredentialMapper credentials,
            IdentityBindingMapper bindings,
            IdentifierGenerator identifierGenerator) {
        this.accounts = accounts;
        this.credentials = credentials;
        this.bindings = bindings;
        this.identifierGenerator = identifierGenerator;
    }

    @Override
    public Optional<Account> findAccount(long id) {
        return Optional.ofNullable(accounts.selectById(id)).map(MybatisLocalIdentityRepository::toAccount);
    }

    @Override
    public Optional<Account> findAccountByLoginName(LoginName loginName) {
        AccountEntity entity = accounts.selectOne(Wrappers.<AccountEntity>lambdaQuery()
                .eq(AccountEntity::getLoginName, loginName.value()));
        return Optional.ofNullable(entity).map(MybatisLocalIdentityRepository::toAccount);
    }

    @Override
    public Optional<Account> findAccountByExternalIdentity(ExternalIdentity identity) {
        Objects.requireNonNull(identity, "identity must not be null");
        IdentityBindingEntity binding = bindings.selectOne(Wrappers.<IdentityBindingEntity>lambdaQuery()
                .eq(IdentityBindingEntity::getProvider, identity.provider())
                .eq(IdentityBindingEntity::getExternalId, identity.externalId()));
        return Optional.ofNullable(binding).flatMap(value -> findAccount(value.getAccountId()));
    }

    @Override
    public List<Account> findAccounts(Collection<Long> accountIds) {
        Objects.requireNonNull(accountIds, "accountIds must not be null");
        if (accountIds.isEmpty()) {
            return List.of();
        }
        return accounts.selectList(Wrappers.<AccountEntity>lambdaQuery()
                .in(AccountEntity::getId, accountIds)
                .orderByAsc(AccountEntity::getLoginName))
                .stream()
                .map(MybatisLocalIdentityRepository::toAccount)
                .toList();
    }

    @Override
    public AccountPage searchAccounts(AccountSearch search) {
        if (search.accountIds().isEmpty()) {
            return AccountPage.empty();
        }
        long total = accounts.selectCount(filterQuery(search));
        if (total == 0) {
            return AccountPage.empty();
        }
        // offset and limit are validated integers, so no caller text reaches the SQL text
        List<AccountEntity> entities = accounts.selectList(filterQuery(search)
                .orderByAsc(AccountEntity::getLoginName)
                .last("limit " + search.limit() + " offset " + search.offset()));
        return new AccountPage(
                entities.stream().map(MybatisLocalIdentityRepository::toAccount).toList(),
                total);
    }

    @Override
    public Account createAccount(LoginName loginName, String displayName) {
        AccountEntity entity = new AccountEntity();
        entity.setLoginName(loginName.value());
        entity.setDisplayName(normalizeDisplayName(displayName));
        entity.setStatus(AccountStatus.ACTIVE.databaseValue());
        try {
            accounts.insert(entity);
        } catch (DuplicateKeyException e) {
            throw loginNameTaken();
        } catch (PersistenceException e) {
            if (isUniqueViolation(e)) {
                throw loginNameTaken();
            }
            throw e;
        }
        return toAccount(entity);
    }

    @Override
    public Account updateProfile(long accountId, String displayName) {
        AccountEntity entity = requireAccountEntity(accountId);
        entity.setDisplayName(normalizeDisplayName(displayName));
        if (accounts.updateById(entity) != 1) {
            throw new IllegalStateException("account was modified concurrently: account " + accountId);
        }
        return toAccount(entity);
    }

    @Override
    public Account updateStatus(long accountId, AccountStatus status) {
        AccountEntity entity = requireAccountEntity(accountId);
        entity.setStatus(status.databaseValue());
        if (accounts.updateById(entity) != 1) {
            throw new IllegalStateException("account was modified concurrently: account " + accountId);
        }
        return toAccount(entity);
    }

    @Override
    public Optional<PasswordCredential> findPasswordCredential(long accountId) {
        PasswordCredentialEntity entity = credentials.selectOne(Wrappers.<PasswordCredentialEntity>lambdaQuery()
                .eq(PasswordCredentialEntity::getAccountId, accountId)
                .eq(PasswordCredentialEntity::getCredentialType, PASSWORD_CREDENTIAL_TYPE));
        return Optional.ofNullable(entity).map(MybatisLocalIdentityRepository::toCredential);
    }

    @Override
    public void setPasswordCredential(long accountId, String passwordHash) {
        if (passwordHash == null || passwordHash.isBlank()) {
            throw new IllegalArgumentException("passwordHash must not be blank");
        }
        requireAccount(accountId);
        credentials.upsertPasswordCredential(
                identifierGenerator.nextId(null).longValue(), accountId, passwordHash, Instant.now());
    }

    @Override
    public IdentityBinding bindExternalIdentity(long accountId, ExternalIdentity identity) {
        Objects.requireNonNull(identity, "identity must not be null");
        requireAccount(accountId);
        IdentityBindingEntity entity = new IdentityBindingEntity();
        entity.setAccountId(accountId);
        entity.setProvider(identity.provider());
        entity.setExternalId(identity.externalId());
        try {
            bindings.insert(entity);
        } catch (DuplicateKeyException e) {
            throw externalIdentityTaken();
        } catch (PersistenceException e) {
            if (isUniqueViolation(e)) {
                throw externalIdentityTaken();
            }
            throw e;
        }
        return toBinding(entity);
    }

    private void requireAccount(long accountId) {
        if (accounts.selectById(accountId) == null) {
            throw new NotFoundException(IdentityErrorCodes.ACCOUNT_NOT_FOUND, "account not found: " + accountId);
        }
    }

    private AccountEntity requireAccountEntity(long accountId) {
        AccountEntity entity = accounts.selectById(accountId);
        if (entity == null) {
            throw new NotFoundException(IdentityErrorCodes.ACCOUNT_NOT_FOUND, "account not found: " + accountId);
        }
        return entity;
    }

    private static LambdaQueryWrapper<AccountEntity> filterQuery(AccountSearch search) {
        LambdaQueryWrapper<AccountEntity> query = Wrappers.lambdaQuery();
        query.in(AccountEntity::getId, search.accountIds());
        if (search.loginName() != null) {
            query.eq(AccountEntity::getLoginName, search.loginName());
        }
        if (search.displayName() != null) {
            query.apply("lower(display_name) = {0}", search.displayName().toLowerCase(Locale.ROOT));
        }
        if (search.displayNameContains() != null) {
            query.apply("strpos(lower(display_name), {0}) > 0", search.displayNameContains().toLowerCase(Locale.ROOT));
        }
        if (search.status() != null) {
            query.eq(AccountEntity::getStatus, search.status().databaseValue());
        }
        return query;
    }

    private static ConflictException loginNameTaken() {
        return new ConflictException(IdentityErrorCodes.LOGIN_NAME_TAKEN, "login name is already taken");
    }

    private static ConflictException externalIdentityTaken() {
        return new ConflictException(IdentityErrorCodes.EXTERNAL_IDENTITY_TAKEN, "external identity is already bound");
    }

    private static boolean isUniqueViolation(Throwable error) {
        Throwable current = error;
        while (current != null) {
            if (current instanceof SQLException sqlException && "23505".equals(sqlException.getSQLState())) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    private static String normalizeDisplayName(String displayName) {
        if (displayName == null) {
            return null;
        }
        String normalized = displayName.strip();
        return normalized.isEmpty() ? null : normalized;
    }

    private static Account toAccount(AccountEntity entity) {
        return new Account(
                entity.getId(),
                entity.getLoginName(),
                entity.getDisplayName(),
                AccountStatus.fromDatabase(entity.getStatus()),
                entity.getCreatedAt(),
                entity.getUpdatedAt(),
                entity.getVersion());
    }

    private static PasswordCredential toCredential(PasswordCredentialEntity entity) {
        return new PasswordCredential(
                entity.getAccountId(),
                entity.getSecretHash(),
                entity.getCreatedAt(),
                entity.getUpdatedAt(),
                entity.getVersion());
    }

    private static IdentityBinding toBinding(IdentityBindingEntity entity) {
        return new IdentityBinding(
                entity.getId(),
                entity.getAccountId(),
                new ExternalIdentity(entity.getProvider(), entity.getExternalId()),
                entity.getCreatedAt(),
                entity.getUpdatedAt(),
                entity.getVersion());
    }
}