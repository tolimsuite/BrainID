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

    public List<Roles> queryEffectiveRolesByUserId(String userId, String instId);

    public List<Roles> inheritanceChain(Roles role, String instId);

    public boolean updateHierarchy(String roleId, String instId, String parentId,
                                   String codePath);

    public int rebaseDescendantCodePaths(String instId, String oldPrefix, String newPrefix,
                                         String roleId);

    public int maxSubtreeDepth(String instId, String prefix, String roleId);

    public void refreshDynamicRoles(Roles dynamicRole);

    public void refreshAllDynamicRoles();

}
