package cn.tolim.brainid.communal.data.authorization;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiPredicate;

public final class PolicyModelMatcher {

    private static final int MAX_ROLE_DEPTH = 10;

    private final PolicyModelDefinition model;

    private final List<PolicyRule> permissions;

    private final List<PolicyRule> memberships;

    public PolicyModelMatcher(PolicyModelDefinition model, List<PolicyRule> permissions,
                              List<PolicyRule> memberships) {
        this.model = model;
        this.permissions = List.copyOf(permissions);
        this.memberships = List.copyOf(memberships);
    }

    public PolicyMatcher.Decision decide(String subject, String domain, String object,
                                         String action) {
        Map<String, String> request = Map.of("sub", subject, "obj", object, "act", action);
        Set<String> roles = model.grouping() ? roles(subject, domain) : Set.of();
        BiPredicate<String, String> grouping = (child, parent) -> roles.contains(parent);
        boolean allowed = false;
        for (PolicyRule rule : permissions) {
            // Conditional rules use the built-in evaluator, so they stay outside the model subset.
            if (rule.conditional() || !PolicyMatcher.matchesDomain(rule.v1(), domain)) {
                continue;
            }
            Map<String, Map<String, String>> policies = new HashMap<>();
            policies.put(rule.ptype(),
                    Map.of("sub", rule.v0(), "obj", rule.v2(), "act", rule.v3()));
            PolicyModelDefinition.Evaluation evaluation =
                    new PolicyModelDefinition.Evaluation(request, policies, grouping);
            if (!model.matcher().matches(evaluation)) {
                continue;
            }
            if (rule.denyEffect()) {
                return PolicyMatcher.Decision.DENY;
            }
            allowed = true;
        }
        return allowed ? PolicyMatcher.Decision.ALLOW : PolicyMatcher.Decision.UNDEFINED;
    }

    private Set<String> roles(String subject, String domain) {
        Set<String> resolved = new LinkedHashSet<>();
        Set<String> visited = new LinkedHashSet<>();
        visited.add(subject);
        Deque<String> pending = new ArrayDeque<>();
        pending.add(subject);
        List<String> level = new ArrayList<>();
        for (int depth = 0; depth < MAX_ROLE_DEPTH && !pending.isEmpty(); depth++) {
            level.clear();
            level.addAll(pending);
            pending.clear();
            for (String current : level) {
                for (PolicyRule rule : memberships) {
                    if (!current.equals(rule.v0())
                            || !PolicyMatcher.matchesDomain(rule.v2(), domain)) {
                        continue;
                    }
                    resolved.add(rule.v1());
                    if (visited.add(rule.v1())) {
                        pending.add(rule.v1());
                    }
                }
            }
        }
        return resolved;
    }
}