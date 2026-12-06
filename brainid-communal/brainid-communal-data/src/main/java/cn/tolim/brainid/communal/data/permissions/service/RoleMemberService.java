package cn.tolim.brainid.communal.data.permissions.service;

import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.permissions.entity.RoleMember;
import cn.tolim.brainid.communal.data.permissions.entity.Roles;
import cn.tolim.brainid.communal.data.jpa.entity.JpaPageResults;
import cn.tolim.brainid.communal.data.jpa.service.IJpaService;

import java.util.List;

public interface RoleMemberService extends IJpaService<RoleMember, String> {

    public int addDynamicRoleMember(Roles dynamicGroup);

    public int deleteDynamicRoleMember(Roles dynamicGroup);

    public int deleteByRoleId(String groupId);

    public int deleteByRoleId(String roleId, String instId);

    @Deprecated
    public List<UserInfo> queryMemberByRoleId(String roleId);

    public List<UserInfo> queryMemberByRoleId(String roleId, String instId);


    public JpaPageResults<Roles> rolesNoMember(RoleMember entity);

    public int countMembers(String roleId, String instId);

}
