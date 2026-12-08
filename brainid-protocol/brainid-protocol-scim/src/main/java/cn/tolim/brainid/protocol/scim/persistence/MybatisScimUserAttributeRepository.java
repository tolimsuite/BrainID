package cn.tolim.brainid.protocol.scim.persistence;

import java.sql.SQLException;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.protocol.scim.error.ScimErrorCodes;
import cn.tolim.brainid.protocol.scim.repository.ScimUserAttributeRepository;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.apache.ibatis.exceptions.PersistenceException;
import org.springframework.dao.DuplicateKeyException;

public final class MybatisScimUserAttributeRepository implements ScimUserAttributeRepository {

    private static final String UNIQUE_VIOLATION = "23505";
    private static final String FOREIGN_KEY_VIOLATION = "23503";

    private final ScimUserAttributeMapper attributes;

    public MybatisScimUserAttributeRepository(ScimUserAttributeMapper attributes) {
        this.attributes = attributes;
    }

    @Override
    public Optional<String> findExternalId(long accountId) {
        return Optional.ofNullable(attributes.selectById(accountId))
                .map(ScimUserAttributeEntity::getExternalId);
    }

    @Override
    public Map<Long, String> findExternalIds(Collection<Long> accountIds) {
        if (accountIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, String> externalIds = new HashMap<>();
        for (ScimUserAttributeEntity entity : attributes.selectList(Wrappers
                .<ScimUserAttributeEntity>lambdaQuery()
                .in(ScimUserAttributeEntity::getAccountId, accountIds))) {
            externalIds.put(entity.getAccountId(), entity.getExternalId());
        }
        return Map.copyOf(externalIds);
    }

    @Override
    public Optional<Long> findAccountIdByExternalId(long tenantId, String externalId) {
        return Optional.ofNullable(attributes.selectOne(Wrappers.<ScimUserAttributeEntity>lambdaQuery()
                .eq(ScimUserAttributeEntity::getTenantId, tenantId)
                .eq(ScimUserAttributeEntity::getExternalId, externalId)))
                .map(ScimUserAttributeEntity::getAccountId);
    }

    @Override
    public void save(long tenantId, long accountId, String externalId) {
        ScimUserAttributeEntity existing = attributes.selectById(accountId);
        if (existing == null) {
            ScimUserAttributeEntity entity = new ScimUserAttributeEntity();
            entity.setAccountId(accountId);
            entity.setTenantId(tenantId);
            entity.setExternalId(externalId);
            insert(entity);
            return;
        }
        existing.setTenantId(tenantId);
        existing.setExternalId(externalId);
        try {
            attributes.updateById(existing);
        } catch (DuplicateKeyException e) {
            throw externalIdTaken(externalId);
        } catch (PersistenceException e) {
            if (isSqlState(e, UNIQUE_VIOLATION)) {
                throw externalIdTaken(externalId);
            }
            throw e;
        }
    }

    @Override
    public void remove(long accountId) {
        attributes.deleteById(accountId);
    }

    private void insert(ScimUserAttributeEntity entity) {
        try {
            attributes.insert(entity);
        } catch (DuplicateKeyException e) {
            throw externalIdTaken(entity.getExternalId());
        } catch (PersistenceException e) {
            if (isSqlState(e, UNIQUE_VIOLATION)) {
                throw externalIdTaken(entity.getExternalId());
            }
            if (isSqlState(e, FOREIGN_KEY_VIOLATION)) {
                throw new NotFoundException(
                        ScimErrorCodes.USER_NOT_FOUND, "account not found: " + entity.getAccountId(), e);
            }
            throw e;
        }
    }

    private static ConflictException externalIdTaken(String externalId) {
        return new ConflictException(
                ScimErrorCodes.UNIQUENESS, "externalId is already used in this tenant: " + externalId);
    }

    private static boolean isSqlState(Throwable error, String sqlState) {
        Throwable current = error;
        while (current != null) {
            if (current instanceof SQLException sqlException && sqlState.equals(sqlException.getSQLState())) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }
}