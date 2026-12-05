package cn.tolim.brainid.communal.data.authorization;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class PolicyMatcher {

    public enum Decision {
        ALLOW,
        DENY,
        UNDEFINED
    }

    private static final String WILDCARD = "*";

    private static final int MAX_ROLE_DEPTH = 10;

    private final List<PolicyRule> permissions;

    private final List<PolicyRule> memberships;

    private final ConditionEvaluator conditionEvaluator;

    public PolicyMatcher(List<PolicyRule> permissions, List<PolicyRule> memberships,
                         ConditionEvaluator conditionEvaluator) {
        this.permissions = List.copyOf(permissions);
        this.memberships = List.copyOf(memberships);
        this.conditionEvaluator = conditionEvaluator;
    }

    public boolean enforce(String subject, String domain, String object, String action,
                           Map<String, Object> context) {
        return decide(subject, domain, object, action, context) == Decision.ALLOW;
    }

    public Decision decide(String subject, String domain, String object, String action,
                           Map<String, Object> context) {
        Set<String> subjects = new LinkedHashSet<>();
        subjects.add(subject);
        subjects.addAll(roles(subject, domain));
        boolean allowed = false;
        for (PolicyRule rule : permissions) {
            if (!subjects.contains(rule.v0())
                    || !matchesDomain(rule.v1(), domain)
                    || !matchesObject(rule.v2(), object)
                    || !matchesAction(rule.v3(), action)) {
                continue;
            }
            ConditionResult condition = conditionResult(rule, context);
            if (condition == ConditionResult.DENY) {
                return Decision.DENY;
            }
            if (condition == ConditionResult.SKIP) {
                continue;
            }
            if (rule.denyEffect()) {
                return Decision.DENY;
            }
            allowed = true;
        }
        return allowed ? Decision.ALLOW : Decision.UNDEFINED;
    }

    public Set<String> roles(String subject) {
        return rolesInternal(subject, null);
    }

    public Set<String> roles(String subject, String domain) {
        return rolesInternal(subject, domain);
    }

    public Set<String> objects(String subject, String domain) {
        Set<String> subjects = subjectsOf(subject, domain);
        Set<String> objects = new LinkedHashSet<>();
        for (PolicyRule rule : permissions) {
            if (subjects.contains(rule.v0()) && matchesDomain(rule.v1(), domain)) {
                objects.add(rule.v2());
            }
        }
        return objects;
    }

    public Set<String> actions(String subject, String domain, String object) {
        Set<String> subjects = subjectsOf(subject, domain);
        Set<String> actions = new LinkedHashSet<>();
        for (PolicyRule rule : permissions) {
            if (subjects.contains(rule.v0())
                    && matchesDomain(rule.v1(), domain)
                    && matchesObject(rule.v2(), object)) {
                actions.add(rule.v3());
            }
        }
        return actions;
    }

    private Set<String> subjectsOf(String subject, String domain) {
        Set<String> subjects = new LinkedHashSet<>();
        subjects.add(subject);
        subjects.addAll(rolesInternal(subject, domain));
        return subjects;
    }

    private Set<String> rolesInternal(String subject, String domain) {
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
                    if (!current.equals(rule.v0()) || !matchesDomain(rule.v2(), domain)) {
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

    private ConditionResult conditionResult(PolicyRule rule, Map<String, Object> context) {
        if (!rule.conditional()) {
            return ConditionResult.ALLOW;
        }
        return conditionEvaluator.evaluate(rule.conditionExpr(), context);
    }

    private static boolean matchesDomain(String pattern, String value) {
        return value == null || value.isBlank()
                || isWildcard(pattern) || pattern.equalsIgnoreCase(value);
    }

    private static boolean matchesObject(String pattern, String value) {
        if (value == null || value.isBlank()) {
            return true;
        }
        if (isWildcard(pattern) || pattern.equalsIgnoreCase(value)) {
            return true;
        }
        if (pattern.endsWith(WILDCARD)) {
            String prefix = pattern.substring(0, pattern.length() - 1);
            return value.toLowerCase(Locale.ROOT).startsWith(prefix.toLowerCase(Locale.ROOT));
        }
        return false;
    }

    private static boolean matchesAction(String pattern, String value) {
        return value == null || value.isBlank()
                || isWildcard(pattern) || pattern.equalsIgnoreCase(value);
    }

    private static boolean isWildcard(String value) {
        return value != null && WILDCARD.equals(value.trim());
    }
}