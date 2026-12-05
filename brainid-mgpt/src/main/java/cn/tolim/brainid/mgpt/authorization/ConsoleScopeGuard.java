package cn.tolim.brainid.mgpt.authorization;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.web.AuthorizationUtils;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.authorization.PolicyEngine;
import cn.tolim.brainid.communal.data.idm.entity.Groups;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;

import java.util.LinkedHashSet;
import java.util.Set;

@Service
public class ConsoleScopeGuard {

    private final PolicyEngine policyEngine;

    public ConsoleScopeGuard(PolicyEngine policyEngine) {
        this.policyEngine = policyEngine;
    }

    public boolean isInstanceAdmin(String instId, String userId) {
        return policyEngine.isInstanceAdmin(instId, userId);
    }

    public boolean hasOrgScope(String instId, String userId) {
        return !policyEngine.orgAdminScopes(instId, userId).isEmpty();
    }

    public boolean hasProjectScope(String instId, String userId) {
        return !policyEngine.projectAdminScopes(instId, userId).isEmpty();
    }

    public boolean isInstanceAdmin(UserInfo user) {
        // The legacy administrator flag lives on the request principal and is absent outside HTTP calls.
        if (RequestContextHolder.getRequestAttributes() == null) {
            return policyEngine.isInstanceAdmin(user.getInstId(), user.getId());
        }
        SignPrincipal principal = AuthorizationUtils.getPrincipal();
        boolean legacyAdministrator = principal != null
                && principal.isRoleAdministrators()
                && user.getId().equals(principal.getUserId());
        return legacyAdministrator
                || policyEngine.isInstanceAdmin(user.getInstId(), user.getId());
    }

    public Set<String> orgScopes(UserInfo user) {
        return policyEngine.orgAdminScopes(user.getInstId(), user.getId());
    }

    public Set<String> projectScopes(UserInfo user) {
        return policyEngine.projectAdminScopes(user.getInstId(), user.getId());
    }

    public boolean canAccessUser(UserInfo actor, UserInfo target) {
        return isInstanceAdmin(actor)
                || (target.getOrgId() != null && orgScopes(actor).contains(target.getOrgId()));
    }

    public void requireUserScope(UserInfo actor, UserInfo target) {
        if (!canAccessUser(actor, target)) {
            throw new NotFoundException("USER_NOT_FOUND",
                    "User was not found: " + target.getId());
        }
    }

    public boolean canAccessApplication(UserInfo actor, Apps application) {
        if (isInstanceAdmin(actor)) {
            return true;
        }
        if (projectScopes(actor).contains(application.getId())) {
            return true;
        }
        String applicationOrgId = application.getOrgId();
        if (applicationOrgId == null) {
            return false;
        }
        Set<String> allowedOrgIds = new LinkedHashSet<>(orgScopes(actor));
        if (actor.getOrgId() != null) {
            allowedOrgIds.add(actor.getOrgId());
        }
        return allowedOrgIds.contains(applicationOrgId);
    }

    public void requireApplicationScope(UserInfo actor, Apps application) {
        if (!canAccessApplication(actor, application)) {
            throw new NotFoundException("APPLICATION_NOT_FOUND",
                    "Application not found: " + application.getId());
        }
    }

    public boolean canAccessGroup(UserInfo actor, Groups group) {
        if (isInstanceAdmin(actor)) {
            return true;
        }
        Set<String> groupOrgIds = groupOrgIds(group);
        if (groupOrgIds.isEmpty()) {
            return false;
        }
        Set<String> allowedOrgIds = new LinkedHashSet<>(orgScopes(actor));
        if (actor.getOrgId() != null) {
            allowedOrgIds.add(actor.getOrgId());
        }
        return allowedOrgIds.containsAll(groupOrgIds);
    }

    public void requireGroupScope(UserInfo actor, Groups group) {
        if (!canAccessGroup(actor, group)) {
            throw new NotFoundException("GROUP_NOT_FOUND",
                    "Group was not found: " + group.getId());
        }
    }

    public void requireOrganizationScope(UserInfo actor, String orgId) {
        if (isInstanceAdmin(actor) || orgScopes(actor).contains(orgId)) {
            return;
        }
        throw new NotFoundException("ORGANIZATION_NOT_FOUND",
                "Organization was not found: " + orgId);
    }

    private static Set<String> groupOrgIds(Groups group) {
        String orgIdsList = group.getOrgIdsList();
        if (orgIdsList == null || orgIdsList.isBlank()) {
            return Set.of();
        }
        Set<String> orgIds = new LinkedHashSet<>();
        for (String value : orgIdsList.split(",")) {
            if (!value.isBlank()) {
                orgIds.add(value.trim());
            }
        }
        return orgIds;
    }
}
