package cn.tolim.brainid.core.tenant.persistence;

import java.util.Map;
import java.util.Optional;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.core.tenant.domain.Tenant;
import cn.tolim.brainid.core.tenant.domain.TenantCode;
import cn.tolim.brainid.core.tenant.domain.TenantProfile;
import cn.tolim.brainid.core.tenant.domain.TenantStatus;
import cn.tolim.brainid.core.tenant.error.TenantErrorCodes;
import cn.tolim.brainid.core.tenant.repository.TenantRepository;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.apache.ibatis.exceptions.PersistenceException;
import org.springframework.dao.DuplicateKeyException;

public final class MybatisTenantRepository implements TenantRepository {

    private final TenantMapper tenants;

    public MybatisTenantRepository(TenantMapper tenants) {
        this.tenants = tenants;
    }

    @Override
    public Optional<Tenant> findById(long id) {
        return Optional.ofNullable(tenants.selectById(id)).map(MybatisTenantRepository::toTenant);
    }

    @Override
    public Optional<Tenant> findByCode(TenantCode code) {
        TenantEntity entity = tenants.selectOne(Wrappers.<TenantEntity>lambdaQuery()
                .eq(TenantEntity::getCode, code.value()));
        return Optional.ofNullable(entity).map(MybatisTenantRepository::toTenant);
    }

    @Override
    public Tenant create(TenantCode code, String name) {
        TenantEntity entity = new TenantEntity();
        entity.setCode(code.value());
        entity.setName(requireName(name));
        entity.setStatus(TenantStatus.ACTIVE.databaseValue());
        try {
            tenants.insert(entity);
        } catch (DuplicateKeyException e) {
            throw tenantCodeTaken();
        } catch (PersistenceException e) {
            if (SqlStates.isUniqueViolation(e)) {
                throw tenantCodeTaken();
            }
            throw e;
        }
        return toTenant(entity);
    }

    @Override
    public Tenant update(long id, String name, TenantStatus status) {
        TenantEntity entity = tenants.selectById(id);
        if (entity == null) {
            throw new NotFoundException(TenantErrorCodes.TENANT_NOT_FOUND, "tenant not found: " + id);
        }
        entity.setName(requireName(name));
        entity.setStatus(status.databaseValue());
        if (tenants.updateById(entity) != 1) {
            throw new IllegalStateException("tenant was modified concurrently: tenant " + id);
        }
        return toTenant(entity);
    }

    @Override
    public Optional<TenantProfile> findProfile(long tenantId) {
        return Optional.ofNullable(tenants.selectById(tenantId)).map(MybatisTenantRepository::toProfile);
    }

    @Override
    public TenantProfile updateProfile(
            long tenantId,
            Map<String, Object> branding,
            Map<String, Object> settings,
            Map<String, Object> quota) {
        TenantEntity entity = tenants.selectById(tenantId);
        if (entity == null) {
            throw new NotFoundException(TenantErrorCodes.TENANT_NOT_FOUND, "tenant not found: " + tenantId);
        }
        entity.setBranding(normalizeMap(branding));
        entity.setSettings(normalizeMap(settings));
        entity.setQuota(normalizeMap(quota));
        if (tenants.updateById(entity) != 1) {
            throw new IllegalStateException("tenant profile was modified concurrently: tenant " + tenantId);
        }
        return toProfile(entity);
    }

    private static String requireName(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("tenant name must not be blank: \"" + name + "\"");
        }
        return name.strip();
    }

    private static Map<String, Object> normalizeMap(Map<String, Object> value) {
        return value == null ? Map.of() : value;
    }

    private static ConflictException tenantCodeTaken() {
        return new ConflictException(TenantErrorCodes.TENANT_CODE_TAKEN, "tenant code is already taken");
    }

    private static Tenant toTenant(TenantEntity entity) {
        return new Tenant(
                entity.getId(),
                new TenantCode(entity.getCode()),
                entity.getName(),
                TenantStatus.fromDatabase(entity.getStatus()),
                entity.getCreatedAt(),
                entity.getUpdatedAt(),
                entity.getVersion());
    }

    private static TenantProfile toProfile(TenantEntity entity) {
        return new TenantProfile(
                entity.getId(),
                entity.getBranding(),
                entity.getSettings(),
                entity.getQuota(),
                entity.getVersion(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }
}