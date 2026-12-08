package cn.tolim.brainid.core.tenant.repository;

import java.util.Map;
import java.util.Optional;

import cn.tolim.brainid.core.tenant.domain.Tenant;
import cn.tolim.brainid.core.tenant.domain.TenantCode;
import cn.tolim.brainid.core.tenant.domain.TenantStatus;
import cn.tolim.brainid.core.tenant.domain.TenantProfile;

public interface TenantRepository {

    Optional<Tenant> findById(long id);

    Optional<Tenant> findByCode(TenantCode code);

    Tenant create(TenantCode code, String name);

    Tenant update(long id, String name, TenantStatus status);

    Optional<TenantProfile> findProfile(long tenantId);

    TenantProfile updateProfile(
            long tenantId,
            Map<String, Object> branding,
            Map<String, Object> settings,
            Map<String, Object> quota);
}