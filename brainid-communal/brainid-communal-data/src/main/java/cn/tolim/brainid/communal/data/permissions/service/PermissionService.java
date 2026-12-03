package cn.tolim.brainid.communal.data.permissions.service;

import cn.tolim.brainid.communal.data.permissions.entity.Permission;
import cn.tolim.brainid.communal.data.jpa.service.IJpaService;

import java.util.List;

public interface PermissionService extends IJpaService<Permission, String> {

    public boolean insertGroupPrivileges(List<Permission> rolePermissionsList);

    public boolean deleteGroupPrivileges(List<Permission> rolePermissionsList);

    public List<Permission> queryGroupPrivileges(Permission rolePermissions);

}
