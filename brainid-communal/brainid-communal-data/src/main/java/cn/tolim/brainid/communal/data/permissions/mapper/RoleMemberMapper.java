package cn.tolim.brainid.communal.data.permissions.mapper;

import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.permissions.entity.RoleMember;
import cn.tolim.brainid.communal.data.permissions.entity.Roles;
import cn.tolim.brainid.communal.data.jpa.IJpaMapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;


public interface RoleMemberMapper extends IJpaMapper<RoleMember, String> {

    public List<RoleMember> memberInRole(RoleMember entity);

    public List<RoleMember> memberNotInRole(RoleMember entity);

    public List<RoleMember> memberPostNotInRole(RoleMember entity);

    public List<Roles> rolesNoMember(RoleMember entity);

    public List<RoleMember> groupInRole(RoleMember entity);

    public List<RoleMember> groupNotInRole(RoleMember entity);

    public int countMembers(@Param("roleId") String roleId, @Param("instId") String instId);

    public int addDynamicRoleMember(Roles dynamicRole);

    public int deleteDynamicRoleMember(Roles dynamicRole);

    public int deleteByRoleId(String roleId);

    public int deleteByRoleIdAndInstId(@Param("roleId") String roleId,
                                       @Param("instId") String instId);

    @Deprecated
    public List<UserInfo> queryMemberByRoleId(String roleId);

    public List<UserInfo> queryMemberByRoleIdAndInstId(@Param("roleId") String roleId,
                                                       @Param("instId") String instId);


}
