package cn.tolim.brainid.core.tenant.persistence;

import java.util.Collection;
import java.util.List;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.core.tenant.domain.OrgUnitMember;
import cn.tolim.brainid.core.tenant.error.TenantErrorCodes;
import cn.tolim.brainid.core.tenant.repository.OrgUnitMemberRepository;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.apache.ibatis.exceptions.PersistenceException;
import org.springframework.dao.DuplicateKeyException;

public final class MybatisOrgUnitMemberRepository implements OrgUnitMemberRepository {

    private final OrgUnitMapper orgUnits;
    private final OrgUnitMemberMapper members;

    public MybatisOrgUnitMemberRepository(OrgUnitMapper orgUnits, OrgUnitMemberMapper members) {
        this.orgUnits = orgUnits;
        this.members = members;
    }

    @Override
    public List<OrgUnitMember> listByOrgUnit(long orgUnitId) {
        requireOrgUnit(orgUnitId);
        return members.selectList(Wrappers.<OrgUnitMemberEntity>lambdaQuery()
                .eq(OrgUnitMemberEntity::getOrgUnitId, orgUnitId)
                .orderByAsc(OrgUnitMemberEntity::getAccountId))
                .stream()
                .map(MybatisOrgUnitMemberRepository::toMember)
                .toList();
    }

    @Override
    public List<OrgUnitMember> listByOrgUnits(Collection<Long> orgUnitIds) {
        if (orgUnitIds.isEmpty()) {
            return List.of();
        }
        return members.selectList(Wrappers.<OrgUnitMemberEntity>lambdaQuery()
                .in(OrgUnitMemberEntity::getOrgUnitId, orgUnitIds)
                .orderByAsc(OrgUnitMemberEntity::getAccountId))
                .stream()
                .map(MybatisOrgUnitMemberRepository::toMember)
                .toList();
    }

    @Override
    public OrgUnitMember add(long orgUnitId, long accountId) {
        requireOrgUnit(orgUnitId);
        OrgUnitMemberEntity entity = new OrgUnitMemberEntity();
        entity.setOrgUnitId(orgUnitId);
        entity.setAccountId(accountId);
        try {
            members.insert(entity);
        } catch (DuplicateKeyException e) {
            throw memberExists(orgUnitId, accountId);
        } catch (PersistenceException e) {
            if (SqlStates.isUniqueViolation(e)) {
                throw memberExists(orgUnitId, accountId);
            }
            // the org unit exists, so a foreign key failure can only come from the account reference
            if (SqlStates.isForeignKeyViolation(e)) {
                throw new NotFoundException(
                        TenantErrorCodes.ORG_UNIT_MEMBER_ACCOUNT_NOT_FOUND,
                        "account not found: " + accountId,
                        e);
            }
            throw e;
        }
        return toMember(entity);
    }

    @Override
    public void remove(long orgUnitId, long accountId) {
        int deleted = members.delete(Wrappers.<OrgUnitMemberEntity>lambdaQuery()
                .eq(OrgUnitMemberEntity::getOrgUnitId, orgUnitId)
                .eq(OrgUnitMemberEntity::getAccountId, accountId));
        if (deleted == 0) {
            throw new NotFoundException(
                    TenantErrorCodes.ORG_UNIT_MEMBER_NOT_FOUND,
                    "org unit member not found for org unit " + orgUnitId + " and account " + accountId);
        }
    }

    private void requireOrgUnit(long orgUnitId) {
        if (orgUnits.selectById(orgUnitId) == null) {
            throw new NotFoundException(TenantErrorCodes.ORG_UNIT_NOT_FOUND, "org unit not found: " + orgUnitId);
        }
    }

    private static ConflictException memberExists(long orgUnitId, long accountId) {
        return new ConflictException(
                TenantErrorCodes.ORG_UNIT_MEMBER_EXISTS,
                "account " + accountId + " is already a member of org unit " + orgUnitId);
    }

    private static OrgUnitMember toMember(OrgUnitMemberEntity entity) {
        return new OrgUnitMember(
                entity.getId(),
                entity.getOrgUnitId(),
                entity.getAccountId(),
                entity.getVersion(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }
}