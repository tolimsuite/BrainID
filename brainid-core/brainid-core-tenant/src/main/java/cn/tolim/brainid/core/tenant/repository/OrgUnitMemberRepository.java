package cn.tolim.brainid.core.tenant.repository;

import java.util.Collection;
import java.util.List;

import cn.tolim.brainid.core.tenant.domain.OrgUnitMember;

public interface OrgUnitMemberRepository {

    List<OrgUnitMember> listByOrgUnit(long orgUnitId);

    List<OrgUnitMember> listByOrgUnits(Collection<Long> orgUnitIds);

    OrgUnitMember add(long orgUnitId, long accountId);

    void remove(long orgUnitId, long accountId);
}