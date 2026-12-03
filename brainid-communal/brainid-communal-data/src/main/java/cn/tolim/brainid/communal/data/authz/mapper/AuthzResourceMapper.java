package cn.tolim.brainid.communal.data.authz.mapper;

import cn.tolim.brainid.communal.data.authz.entity.QueryAppResourceDto;
import cn.tolim.brainid.communal.data.authz.entity.QueryGroupMembersDto;
import cn.tolim.brainid.communal.data.authz.entity.QueryRoleMembersDto;
import cn.tolim.brainid.communal.data.idm.entity.Groups;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.permissions.entity.Resources;
import cn.tolim.brainid.communal.data.permissions.entity.Roles;
import cn.tolim.brainid.communal.data.jpa.IJpaMapper;

import java.util.List;

public interface AuthzResourceMapper extends IJpaMapper<UserInfo, String> {

    public List<Resources> queryResourcesByGroupId(QueryAppResourceDto dto);

    public List<Resources> queryResourcesByRoleId(QueryAppResourceDto dto);


    public List<Groups> queryGroupsByMembers(QueryGroupMembersDto dto);

    public List<Roles> queryRolesByMembers(QueryRoleMembersDto dto);


}
