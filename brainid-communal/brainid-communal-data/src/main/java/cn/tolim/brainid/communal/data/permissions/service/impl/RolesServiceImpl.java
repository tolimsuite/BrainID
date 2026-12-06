package cn.tolim.brainid.communal.data.permissions.service.impl;

import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.core.util.text.StrUtils;
import cn.tolim.brainid.communal.data.jpa.service.impl.JpaServiceImpl;
import cn.tolim.brainid.communal.data.organization.entity.Institutions;
import cn.tolim.brainid.communal.data.organization.service.InstitutionsService;
import cn.tolim.brainid.communal.data.permissions.RoleTree;
import cn.tolim.brainid.communal.data.permissions.entity.Roles;
import cn.tolim.brainid.communal.data.permissions.mapper.RolesMapper;
import cn.tolim.brainid.communal.data.permissions.service.RoleMemberService;
import cn.tolim.brainid.communal.data.permissions.service.RolesService;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Repository;

import java.sql.Types;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Repository
public class RolesServiceImpl extends JpaServiceImpl<RolesMapper, Roles, String> implements RolesService {
    static final Logger _logger = LoggerFactory.getLogger(RolesServiceImpl.class);
    private static final Set<String> PROTECTED_ROLE_IDS =
            Set.of("ROLE_ADMINISTRATORS", "ROLE_ALL_USER", "-1");

    @Autowired
    RoleMemberService roleMemberService;

    @Autowired
    InstitutionsService institutionsService;

    @Override
    public List<Roles> queryDynamicRoles(Roles groups) {
        return this.getMapper().queryDynamicRoles(groups);
    }

    @Override
    public boolean deleteById(String roleId) {
        return deleteById(roleId, null);
    }

    @Override
    public boolean deleteById(String roleId, String instId) {
        if (StringUtils.isBlank(roleId)) {
            return false;
        }
        if (instId == null && isProtectedRole(roleId)) {
            return false;
        }
        if (instId != null && isProtectedRole(roleId, instId)) {
            return false;
        }
        boolean deleted = instId == null ? super.deleteById(roleId) : super.delete(roleId, instId);
        if (deleted) {
            if (instId == null) {
                roleMemberService.deleteByRoleId(roleId);
            } else {
                roleMemberService.deleteByRoleId(roleId, instId);
            }
        }
        return deleted;
    }

    @Override
    public boolean deleteBatch(List<String> idList) {
        if (idList == null || idList.isEmpty()) {
            return false;
        }
        boolean deleted = false;
        for (String id : idList) {
            deleted = deleteById(id) || deleted;
        }
        return deleted;
    }

    @Override
    @Deprecated
    public List<Roles> queryRolesByUserId(String userId) {
        return this.getMapper().queryRolesByUserId(userId);
    }

    @Override
    public List<Roles> queryRolesByUserId(String userId, String instId) {
        return this.getMapper().queryRolesByUserIdAndInstId(userId, instId);
    }

    @Override
    public List<Roles> queryEffectiveRolesByUserId(String userId, String instId) {
        return this.getMapper().queryEffectiveRolesByUserIdAndInstId(userId, instId);
    }

    @Override
    public List<Roles> inheritanceChain(Roles role, String instId) {
        List<String> chainIds = RoleTree.chainIds(RoleTree.currentPath(role));
        Map<String, Roles> rolesById = new HashMap<>();
        for (Roles row : this.getMapper().queryRolesByIdsAndInstId(chainIds, instId)) {
            rolesById.put(row.getId(), row);
        }
        List<Roles> chain = new ArrayList<>();
        for (String roleId : chainIds) {
            Roles row = rolesById.get(roleId);
            if (row != null) {
                chain.add(row);
            }
        }
        return chain;
    }

    @Override
    public boolean updateHierarchy(String roleId, String instId, String parentId,
                                   String codePath) {
        return this.getMapper().updateHierarchy(roleId, instId, parentId, codePath) > 0;
    }

    @Override
    public int rebaseDescendantCodePaths(String instId, String oldPrefix, String newPrefix,
                                         String roleId) {
        return this.getMapper().rebaseDescendantCodePaths(instId, oldPrefix, newPrefix, roleId);
    }

    @Override
    public int maxSubtreeDepth(String instId, String prefix, String roleId) {
        return this.getMapper().maxSubtreeDepth(instId, prefix, roleId);
    }

    @Override
    public void refreshDynamicRoles(Roles dynamicRole) {
        if (dynamicRole.getCategory() == null) {
            return;
        }
        if (dynamicRole.getCategory().equals(Roles.Category.DYNAMIC)) {
            if (StringUtils.isNotBlank(dynamicRole.getOrgIdsList())) {
                dynamicRole.setOrgIds(StrUtils.string2List(dynamicRole.getOrgIdsList(), ","));
                _logger.debug("OrgIds {}", dynamicRole.getOrgIds());
            }
            roleMemberService.deleteDynamicRoleMember(dynamicRole);
            roleMemberService.addDynamicRoleMember(dynamicRole);
        }
    }

    @Override
    public void refreshAllDynamicRoles() {
        List<Institutions> instList =
                institutionsService.find("where status = ? ", new Object[]{ConstsStatus.ACTIVE}, new int[]{Types.INTEGER});
        for (Institutions inst : instList) {
            Roles role = new Roles();
            role.setInstId(inst.getId());
            List<Roles> rolesList = queryDynamicRoles(role);
            for (Roles r : rolesList) {
                _logger.debug("role {}", r);
                refreshDynamicRoles(r);
            }
        }
    }

    private boolean isProtectedRole(String roleId, String instId) {
        if (PROTECTED_ROLE_IDS.stream().anyMatch(id -> id.equalsIgnoreCase(roleId))) {
            return true;
        }
        Roles role = get(roleId, instId);
        return role != null && role.getRoleCode() != null
                && PROTECTED_ROLE_IDS.stream()
                .anyMatch(id -> id.equalsIgnoreCase(role.getRoleCode()));
    }

    private boolean isProtectedRole(String roleId) {
        if (PROTECTED_ROLE_IDS.stream().anyMatch(id -> id.equalsIgnoreCase(roleId))) {
            return true;
        }
        Roles role = get(roleId);
        return role != null && role.getRoleCode() != null
                && PROTECTED_ROLE_IDS.stream()
                .anyMatch(id -> id.equalsIgnoreCase(role.getRoleCode()));
    }

}
