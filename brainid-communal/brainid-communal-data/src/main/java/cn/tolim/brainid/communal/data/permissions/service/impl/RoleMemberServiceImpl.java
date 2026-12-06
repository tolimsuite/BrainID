package cn.tolim.brainid.communal.data.permissions.service.impl;

import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.permissions.entity.RoleMember;
import cn.tolim.brainid.communal.data.permissions.entity.Roles;
import cn.tolim.brainid.communal.data.permissions.mapper.RoleMemberMapper;
import cn.tolim.brainid.communal.data.permissions.service.RoleMemberService;
import cn.tolim.brainid.communal.data.jpa.entity.JpaPageResults;
import cn.tolim.brainid.communal.data.jpa.service.impl.JpaServiceImpl;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class RoleMemberServiceImpl extends JpaServiceImpl<RoleMemberMapper, RoleMember, String> implements RoleMemberService {
    static final Logger _logger = LoggerFactory.getLogger(RoleMemberServiceImpl.class);

    @Override
    public int addDynamicRoleMember(Roles dynamicGroup) {
        return getMapper().addDynamicRoleMember(dynamicGroup);
    }

    @Override
    public int deleteDynamicRoleMember(Roles dynamicGroup) {
        return getMapper().deleteDynamicRoleMember(dynamicGroup);
    }

    @Override
    public int deleteByRoleId(String groupId) {
        return getMapper().deleteByRoleId(groupId);
    }

    @Override
    public int deleteByRoleId(String roleId, String instId) {
        return getMapper().deleteByRoleIdAndInstId(roleId, instId);
    }

    @Override
    @Deprecated
    public List<UserInfo> queryMemberByRoleId(String roleId) {
        return getMapper().queryMemberByRoleId(roleId);
    }

    @Override
    public List<UserInfo> queryMemberByRoleId(String roleId, String instId) {
        return getMapper().queryMemberByRoleIdAndInstId(roleId, instId);
    }


    @Override
    public JpaPageResults<Roles> rolesNoMember(RoleMember entity) {
        entity.build();
        List<Roles> resultslist = null;
        try {
            resultslist = getMapper().rolesNoMember(entity);
        } catch (Exception e) {
            _logger.error("fetchPageResults Exception ", e);
        }
        Integer records = JpaPageResults.parseRecords(resultslist);
        Integer totalCount = fetchCount(entity, resultslist);
        return new JpaPageResults<Roles>(entity.getPageNumber(), entity.getPageSize(), records, totalCount, resultslist);
    }

    @Override
    public int countMembers(String roleId, String instId) {
        return getMapper().countMembers(roleId, instId);
    }

}
