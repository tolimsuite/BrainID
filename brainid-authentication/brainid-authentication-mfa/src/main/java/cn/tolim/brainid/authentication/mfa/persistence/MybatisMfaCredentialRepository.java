package cn.tolim.brainid.authentication.mfa.persistence;

import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.authentication.mfa.credential.MfaCredential;
import cn.tolim.brainid.authentication.mfa.credential.MfaCredentialRepository;
import cn.tolim.brainid.authentication.mfa.credential.MfaCredentialType;
import cn.tolim.brainid.authentication.mfa.credential.NewMfaCredential;
import cn.tolim.brainid.authentication.mfa.error.MfaErrorCodes;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.apache.ibatis.exceptions.PersistenceException;
import org.springframework.dao.DuplicateKeyException;

public final class MybatisMfaCredentialRepository implements MfaCredentialRepository {

    private static final String UNIQUE_VIOLATION = "23505";
    private static final String FOREIGN_KEY_VIOLATION = "23503";

    private final MfaCredentialMapper credentials;

    public MybatisMfaCredentialRepository(MfaCredentialMapper credentials) {
        this.credentials = credentials;
    }

    @Override
    public MfaCredential create(NewMfaCredential credential) {
        MfaCredentialEntity entity = new MfaCredentialEntity();
        entity.setAccountId(credential.accountId());
        entity.setFactorType(credential.type().databaseValue());
        entity.setName(credential.name());
        entity.setSecretKeyId(credential.secretKeyId());
        entity.setCredentialId(credential.credentialId());
        entity.setCredentialJson(credential.webauthn());
        entity.setSignCount(credential.signCount());
        entity.setDisabled(false);
        entity.setVersion(0);
        try {
            credentials.insert(entity);
        } catch (DuplicateKeyException e) {
            throw duplicateCredential(credential);
        } catch (PersistenceException e) {
            if (isForeignKeyViolation(e)) {
                throw new NotFoundException(
                        MfaErrorCodes.MFA_ACCOUNT_NOT_FOUND, "mfa account not found: " + credential.accountId());
            }
            if (isUniqueViolation(e)) {
                throw duplicateCredential(credential);
            }
            throw e;
        }
        return toCredential(entity);
    }

    @Override
    public List<MfaCredential> findByAccountId(long accountId) {
        return credentials.selectList(Wrappers.<MfaCredentialEntity>lambdaQuery()
                        .eq(MfaCredentialEntity::getAccountId, accountId)
                        .orderByAsc(MfaCredentialEntity::getId))
                .stream()
                .map(MybatisMfaCredentialRepository::toCredential)
                .toList();
    }

    @Override
    public List<MfaCredential> findEnabled(long accountId, MfaCredentialType type) {
        Objects.requireNonNull(type, "type must not be null");
        return credentials.selectList(Wrappers.<MfaCredentialEntity>lambdaQuery()
                        .eq(MfaCredentialEntity::getAccountId, accountId)
                        .eq(MfaCredentialEntity::getFactorType, type.databaseValue())
                        .eq(MfaCredentialEntity::getDisabled, false)
                        .orderByAsc(MfaCredentialEntity::getId))
                .stream()
                .map(MybatisMfaCredentialRepository::toCredential)
                .toList();
    }

    @Override
    public Optional<MfaCredential> findById(long accountId, long credentialId) {
        MfaCredentialEntity entity = credentials.selectOne(Wrappers.<MfaCredentialEntity>lambdaQuery()
                .eq(MfaCredentialEntity::getId, credentialId)
                .eq(MfaCredentialEntity::getAccountId, accountId));
        return Optional.ofNullable(entity).map(MybatisMfaCredentialRepository::toCredential);
    }

    @Override
    public Optional<MfaCredential> findByCredentialId(String credentialId) {
        MfaCredentialEntity entity = credentials.selectOne(Wrappers.<MfaCredentialEntity>lambdaQuery()
                .eq(MfaCredentialEntity::getCredentialId, credentialId));
        return Optional.ofNullable(entity).map(MybatisMfaCredentialRepository::toCredential);
    }

    @Override
    public long countEnabled(long accountId, MfaCredentialType type) {
        Objects.requireNonNull(type, "type must not be null");
        return credentials.selectCount(Wrappers.<MfaCredentialEntity>lambdaQuery()
                .eq(MfaCredentialEntity::getAccountId, accountId)
                .eq(MfaCredentialEntity::getFactorType, type.databaseValue())
                .eq(MfaCredentialEntity::getDisabled, false));
    }

    @Override
    public boolean existsEnabledByName(long accountId, MfaCredentialType type, String name) {
        Objects.requireNonNull(type, "type must not be null");
        return credentials.selectCount(Wrappers.<MfaCredentialEntity>lambdaQuery()
                .eq(MfaCredentialEntity::getAccountId, accountId)
                .eq(MfaCredentialEntity::getFactorType, type.databaseValue())
                .eq(MfaCredentialEntity::getDisabled, false)
                .apply("lower(name) = {0}", name.toLowerCase(Locale.ROOT))) > 0;
    }

    @Override
    public boolean markUsed(long accountId, long credentialId, Instant usedAt) {
        return credentials.markUsed(accountId, credentialId, usedAt) == 1;
    }

    @Override
    public boolean disable(long accountId, long credentialId, Instant updatedAt) {
        return credentials.disable(accountId, credentialId, updatedAt) == 1;
    }

    @Override
    public boolean advanceSignatureCounter(
            long accountId, long credentialId, long expectedSignCount, long newSignCount, Instant usedAt) {
        return credentials.advanceSignatureCounter(
                accountId, credentialId, expectedSignCount, newSignCount, usedAt) == 1;
    }

    private static ConflictException duplicateCredential(NewMfaCredential credential) {
        if (credential.type() == MfaCredentialType.WEBAUTHN) {
            return new ConflictException(
                    MfaErrorCodes.MFA_CREDENTIAL_ALREADY_REGISTERED, "webauthn credential is already registered");
        }
        return new ConflictException(
                MfaErrorCodes.MFA_CREDENTIAL_ALREADY_REGISTERED, "totp credential is already registered");
    }

    private static boolean isUniqueViolation(Throwable error) {
        return hasSqlState(error, UNIQUE_VIOLATION);
    }

    private static boolean isForeignKeyViolation(Throwable error) {
        return hasSqlState(error, FOREIGN_KEY_VIOLATION);
    }

    private static boolean hasSqlState(Throwable error, String sqlState) {
        Throwable current = error;
        while (current != null) {
            if (current instanceof SQLException sqlException && sqlState.equals(sqlException.getSQLState())) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    private static MfaCredential toCredential(MfaCredentialEntity entity) {
        return new MfaCredential(
                entity.getId(),
                entity.getAccountId(),
                MfaCredentialType.fromDatabase(entity.getFactorType()),
                entity.getName(),
                entity.getSecretKeyId(),
                entity.getCredentialId(),
                entity.getCredentialJson(),
                entity.getSignCount() == null ? 0 : entity.getSignCount(),
                Boolean.TRUE.equals(entity.getDisabled()),
                entity.getLastUsedAt(),
                entity.getVersion(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }
}