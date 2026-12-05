package cn.tolim.brainid.communal.data.authorization;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class ConsoleRoleResolver {

    private final PolicyEngine policyEngine;

    public ConsoleRoleResolver(PolicyEngine policyEngine) {
        this.policyEngine = policyEngine;
    }

    public List<ConsoleMembership> memberships(String instId, String userId) {
        List<ConsoleMembership> memberships = new ArrayList<>();
        for (PolicyRule rule : policyEngine.rules(instId, PolicyRule.TYPE_GROUPING)) {
            if (!userId.equals(rule.v0()) || !ConsoleRole.isConsoleRole(rule.v1())) {
                continue;
            }
            memberships.add(new ConsoleMembership(userId, ConsoleRole.fromRoleName(rule.v1()),
                    rule.v2(), rule.id()));
        }
        return memberships;
    }

    public ConsoleMembership grant(String instId, String userId, ConsoleRole role,
                                   String scopeId, String createdBy) {
        PolicyRule rule = policyEngine.addRule(instId,
                PolicyDefinition.grouping(userId, role.roleName(), scopeId), createdBy);
        return new ConsoleMembership(userId, role, scopeId, rule.id());
    }

    public void revoke(String instId, String userId, ConsoleRole role, String scopeId) {
        boolean removed = false;
        for (ConsoleMembership membership : memberships(instId, userId)) {
            if (membership.role() == role && scopeId.equals(membership.scopeId())) {
                policyEngine.deleteRule(instId, membership.id());
                removed = true;
            }
        }
        if (!removed) {
            throw new NotFoundException("CONSOLE_MEMBER_NOT_FOUND",
                    "Console membership was not found for user " + userId
                            + " and role " + role.name());
        }
    }

    public record ConsoleMembership(String userId, ConsoleRole role, String scopeId, String id) {
    }
}