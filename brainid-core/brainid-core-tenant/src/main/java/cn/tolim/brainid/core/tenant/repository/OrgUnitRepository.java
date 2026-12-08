package cn.tolim.brainid.core.tenant.repository;

import java.util.List;
import java.util.Optional;

import cn.tolim.brainid.core.tenant.domain.OrgUnit;
import cn.tolim.brainid.core.tenant.domain.OrgUnitStatus;

public interface OrgUnitRepository {

    Optional<OrgUnit> findById(long id);

    Optional<OrgUnit> findByTenantAndCode(long tenantId, String code);

    List<OrgUnit> listByTenant(long tenantId);

    OrgUnit create(long tenantId, Long parentId, String code, String name);

    OrgUnit rename(long id, String name);

    OrgUnit updateStatus(long id, OrgUnitStatus status);
}