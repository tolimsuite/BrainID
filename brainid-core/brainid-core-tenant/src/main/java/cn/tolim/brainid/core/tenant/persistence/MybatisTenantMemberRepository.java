package cn.tolim.brainid.core.tenant.persistence;

import java.util.List;
import java.util.Optional;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.core.tenant.domain.TenantMember;
import cn.tolim.brainid.core.tenant.domain.TenantMemberStatus;
import cn.tolim.brainid.core.tenant.error.TenantErrorCodes;
import cn.tolim.brainid.core.tenant.repository.TenantMemberRepository;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.apache.ibatis.exceptions.PersistenceException;
import org.springframework.dao.DuplicateKeyException;

public final class MybatisTenantMemberRepository implements TenantMemberRepository {

    private final TenantMapper tenants;
    private final TenantMemberMapper members;

    public MybatisTenantMemberRepository(TenantMapper tenants, TenantMemberMapper members) {
        this.tenants = tenants;
        this.members = members;
    }

    @Override
    public Optional<TenantMember> findByTenantAndAccount(long tenantId, long accountId) {
        return Optional.ofNullable(members.selectOne(Wrappers.<TenantMemberEntity>lambdaQuery()
                .eq(TenantMemberEntity::getTenantId, tenantId)
                .eq(TenantMemberEntity::getAccountId, accountId)))
                .map(MybatisTenantMemberRepository::toMember);
    }

    @Override
    public List<TenantMember> listByTenant(long tenantId) {
        return members.selectList(Wrappers.<TenantMemberEntity>lambdaQuery()
                .eq(TenantMemberEntity::getTenantId, tenantId)
                .orderByAsc(TenantMemberEntity::getId))
                .stream()
                .map(MybatisTenantMemberRepository::toMember)
                .toList();
    }

    @Override
    public List<TenantMember> listByAccount(long accountId) {
        return members.selectList(Wrappers.<TenantMemberEntity>lambdaQuery()
                .eq(TenantMemberEntity::getAccountId, accountId)
                .orderByAsc(TenantMemberEntity::getId))
                .stream()
                .map(MybatisTenantMemberRepository::toMember)
                .toList();
    }

    @Override
    public TenantMember add(long tenantId, long accountId) {
        requireTenant(tenantId);
        TenantMemberEntity entity = new TenantMemberEntity();
        entity.setTenantId(tenantId);
        entity.setAccountId(accountId);
        entity.setStatus(TenantMemberStatus.ACTIVE.databaseValue());
        try {
            members.insert(entity);
        } catch (DuplicateKeyException e) {
            throw memberExists(tenantId, accountId);
        } catch (PersistenceException e) {
            if (SqlStates.isUniqueViolation(e)) {
                throw memberExists(tenantId, accountId);
            }
            // the tenant exists, so a foreign key failure can only come from the account reference
            if (SqlStates.isForeignKeyViolation(e)) {
                throw new NotFoundException(
                        TenantErrorCodes.TENANT_MEMBER_ACCOUNT_NOT_FOUND,
                        "account not found: " + accountId,
                        e);
            }
            throw e;
        }
        return toMember(entity);
    }

    @Override
    public TenantMember updateStatus(long tenantId, long accountId, TenantMemberStatus status) {
        TenantMemberEntity entity = members.selectOne(Wrappers.<TenantMemberEntity>lambdaQuery()
                .eq(TenantMemberEntity::getTenantId, tenantId)
                .eq(TenantMemberEntity::getAccountId, accountId));
        if (entity == null) {
            throw new NotFoundException(
                    TenantErrorCodes.TENANT_MEMBER_NOT_FOUND,
                    "tenant member not found for tenant " + tenantId + " and account " + accountId);
        }
        entity.setStatus(status.databaseValue());
        if (members.updateById(entity) != 1) {
            throw new IllegalStateException(
                    "tenant member was modified concurrently: tenant " + tenantId + " account " + accountId);
        }
        return toMember(entity);
    }

    @Override
    public void remove(long tenantId, long accountId) {
        int deleted = members.delete(Wrappers.<TenantMemberEntity>lambdaQuery()
                .eq(TenantMemberEntity::getTenantId, tenantId)
                .eq(TenantMemberEntity::getAccountId, accountId));
        if (deleted == 0) {
            throw new NotFoundException(
                    TenantErrorCodes.TENANT_MEMBER_NOT_FOUND,
                    "tenant member not found for tenant " + tenantId + " and account " + accountId);
        }
    }

    private void requireTenant(long tenantId) {
        if (tenants.selectById(tenantId) == null) {
            throw new NotFoundException(TenantErrorCodes.TENANT_NOT_FOUND, "tenant not found: " + tenantId);
        }
    }

    private static ConflictException memberExists(long tenantId, long accountId) {
        return new ConflictException(
                TenantErrorCodes.TENANT_MEMBER_EXISTS,
                "account " + accountId + " is already a member of tenant " + tenantId);
    }

    private static TenantMember toMember(TenantMemberEntity entity) {
        return new TenantMember(
                entity.getId(),
                entity.getTenantId(),
                entity.getAccountId(),
                TenantMemberStatus.fromDatabase(entity.getStatus()),
                entity.getVersion(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }
}