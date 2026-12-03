package cn.tolim.brainid.communal.data.permissions.service;

import cn.tolim.brainid.communal.data.permissions.entity.Roles;
import cn.tolim.brainid.communal.data.jpa.service.IJpaService;

import java.util.List;

public interface RolesService extends IJpaService<Roles, String> {

    public List<Roles> queryDynamicRoles(Roles groups);

    @Override
    public boolean deleteById(String groupId);

    public boolean deleteById(String roleId, String instId);

    @Deprecated
    public List<Roles> queryRolesByUserId(String userId);

    public List<Roles> queryRolesByUserId(String userId, String instId);

    public void refreshDynamicRoles(Roles dynamicRole);

    public void refreshAllDynamicRoles();

}
