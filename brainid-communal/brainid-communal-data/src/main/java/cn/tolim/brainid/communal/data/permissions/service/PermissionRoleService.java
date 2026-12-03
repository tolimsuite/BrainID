package cn.tolim.brainid.communal.data.permissions.service;

import cn.tolim.brainid.communal.data.permissions.entity.PermissionRole;
import cn.tolim.brainid.communal.data.jpa.service.IJpaService;

import java.util.List;

public interface PermissionRoleService extends IJpaService<PermissionRole, String> {

    public boolean insertPermissionRoles(List<PermissionRole> permissionRolesList);

    public boolean deletePermissionRoles(List<PermissionRole> permissionRolesList);

    public List<PermissionRole> queryPermissionRoles(PermissionRole permissionRole);

}
