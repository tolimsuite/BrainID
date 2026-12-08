package cn.tolim.brainid.core.tenant.repository;

import java.util.List;
import java.util.Optional;

import cn.tolim.brainid.core.tenant.domain.TenantMember;
import cn.tolim.brainid.core.tenant.domain.TenantMemberStatus;

public interface TenantMemberRepository {

    Optional<TenantMember> findByTenantAndAccount(long tenantId, long accountId);

    List<TenantMember> listByTenant(long tenantId);

    List<TenantMember> listByAccount(long accountId);

    TenantMember add(long tenantId, long accountId);

    TenantMember updateStatus(long tenantId, long accountId, TenantMemberStatus status);

    void remove(long tenantId, long accountId);
}