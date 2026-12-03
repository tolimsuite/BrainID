package cn.tolim.brainid.communal.data.permissions.mapper;

import cn.tolim.brainid.communal.data.permissions.entity.Permission;
import cn.tolim.brainid.communal.data.jpa.IJpaMapper;

import java.util.List;


public interface PermissionMapper extends IJpaMapper<Permission, String> {

    public int insertGroupPrivileges(List<Permission> groupPrivilegesList);

    public int deleteGroupPrivileges(List<Permission> groupPrivilegesList);

    public List<Permission> queryGroupPrivileges(Permission groupPrivileges);

}
