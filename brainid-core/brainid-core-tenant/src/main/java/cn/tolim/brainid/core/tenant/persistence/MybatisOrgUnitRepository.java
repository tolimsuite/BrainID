package cn.tolim.brainid.core.tenant.persistence;

import java.util.List;
import java.util.Optional;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.core.tenant.domain.OrgUnit;
import cn.tolim.brainid.core.tenant.domain.OrgUnitStatus;
import cn.tolim.brainid.core.tenant.error.TenantErrorCodes;
import cn.tolim.brainid.core.tenant.repository.OrgUnitRepository;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.apache.ibatis.exceptions.PersistenceException;
import org.springframework.dao.DuplicateKeyException;

public final class MybatisOrgUnitRepository implements OrgUnitRepository {

    private final TenantMapper tenants;
    private final OrgUnitMapper orgUnits;

    public MybatisOrgUnitRepository(TenantMapper tenants, OrgUnitMapper orgUnits) {
        this.tenants = tenants;
        this.orgUnits = orgUnits;
    }

    @Override
    public Optional<OrgUnit> findById(long id) {
        return Optional.ofNullable(orgUnits.selectById(id)).map(MybatisOrgUnitRepository::toOrgUnit);
    }

    @Override
    public Optional<OrgUnit> findByTenantAndCode(long tenantId, String code) {
        return Optional.ofNullable(orgUnits.selectOne(Wrappers.<OrgUnitEntity>lambdaQuery()
                .eq(OrgUnitEntity::getTenantId, tenantId)
                .eq(OrgUnitEntity::getCode, code)))
                .map(MybatisOrgUnitRepository::toOrgUnit);
    }

    @Override
    public List<OrgUnit> listByTenant(long tenantId) {
        return orgUnits.selectList(Wrappers.<OrgUnitEntity>lambdaQuery()
                .eq(OrgUnitEntity::getTenantId, tenantId)
                .orderByAsc(OrgUnitEntity::getCode))
                .stream()
                .map(MybatisOrgUnitRepository::toOrgUnit)
                .toList();
    }

    @Override
    public OrgUnit create(long tenantId, Long parentId, String code, String name) {
        String normalizedCode = requireCode(code);
        String normalizedName = requireName(name);
        requireTenant(tenantId);
        if (parentId != null) {
            requireParentInTenant(tenantId, parentId);
        }
        OrgUnitEntity entity = new OrgUnitEntity();
        entity.setTenantId(tenantId);
        entity.setParentId(parentId);
        entity.setCode(normalizedCode);
        entity.setName(normalizedName);
        entity.setStatus(OrgUnitStatus.ACTIVE.databaseValue());
        try {
            orgUnits.insert(entity);
        } catch (DuplicateKeyException e) {
            throw orgUnitCodeTaken(tenantId, normalizedCode);
        } catch (PersistenceException e) {
            if (SqlStates.isUniqueViolation(e)) {
                throw orgUnitCodeTaken(tenantId, normalizedCode);
            }
            throw e;
        }
        return toOrgUnit(entity);
    }

    @Override
    public OrgUnit rename(long id, String name) {
        String normalizedName = requireName(name);
        OrgUnitEntity entity = requireEntity(id);
        entity.setName(normalizedName);
        if (orgUnits.updateById(entity) != 1) {
            throw new IllegalStateException("org unit was modified concurrently: org unit " + id);
        }
        return toOrgUnit(entity);
    }

    @Override
    public OrgUnit updateStatus(long id, OrgUnitStatus status) {
        OrgUnitEntity entity = requireEntity(id);
        entity.setStatus(status.databaseValue());
        if (orgUnits.updateById(entity) != 1) {
            throw new IllegalStateException("org unit was modified concurrently: org unit " + id);
        }
        return toOrgUnit(entity);
    }

    private OrgUnitEntity requireEntity(long id) {
        OrgUnitEntity entity = orgUnits.selectById(id);
        if (entity == null) {
            throw new NotFoundException(TenantErrorCodes.ORG_UNIT_NOT_FOUND, "org unit not found: " + id);
        }
        return entity;
    }

    private void requireTenant(long tenantId) {
        if (tenants.selectById(tenantId) == null) {
            throw new NotFoundException(TenantErrorCodes.TENANT_NOT_FOUND, "tenant not found: " + tenantId);
        }
    }

    private void requireParentInTenant(long tenantId, long parentId) {
        OrgUnitEntity parent = orgUnits.selectById(parentId);
        if (parent == null) {
            throw new NotFoundException(
                    TenantErrorCodes.ORG_UNIT_PARENT_NOT_FOUND, "org unit parent not found: " + parentId);
        }
        if (parent.getTenantId() != tenantId) {
            throw new ValidationException(
                    TenantErrorCodes.ORG_UNIT_PARENT_TENANT_MISMATCH,
                    "org unit parent " + parentId + " belongs to a different tenant");
        }
    }

    private static String requireCode(String code) {
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("org unit code must not be blank: \"" + code + "\"");
        }
        return code.strip();
    }

    private static String requireName(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("org unit name must not be blank: \"" + name + "\"");
        }
        return name.strip();
    }

    private static ConflictException orgUnitCodeTaken(long tenantId, String code) {
        return new ConflictException(
                TenantErrorCodes.ORG_UNIT_CODE_TAKEN,
                "org unit code \"" + code + "\" is already taken in tenant " + tenantId);
    }

    private static OrgUnit toOrgUnit(OrgUnitEntity entity) {
        return new OrgUnit(
                entity.getId(),
                entity.getTenantId(),
                entity.getParentId(),
                entity.getCode(),
                entity.getName(),
                OrgUnitStatus.fromDatabase(entity.getStatus()),
                entity.getVersion(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }
}