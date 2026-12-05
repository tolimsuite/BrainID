package cn.tolim.brainid.communal.data.authorization;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class PolicyMatcherTest {

    private static final String INSTANCE = "inst-1";

    @Test
    void wildcardRuleAllowsAnyObjectAndAction() {
        PolicyMatcher matcher = matcher(List.of(rule("user-1", "*", "*", "*", null, null)),
                List.of(), true);

        assertThat(matcher.enforce("user-1", INSTANCE, "/apps/portal", "read", Map.of()))
                .isTrue();
    }

    @Test
    void exactObjectAndActionMatchIsCaseInsensitive() {
        PolicyMatcher matcher = matcher(
                List.of(rule("user-1", INSTANCE, "/apps/portal", "read", null, null)),
                List.of(), true);

        assertThat(matcher.enforce("user-1", INSTANCE, "/apps/portal", "READ", Map.of()))
                .isTrue();
        assertThat(matcher.enforce("user-1", INSTANCE, "/apps/other", "read", Map.of()))
                .isFalse();
    }

    @Test
    void prefixWildcardMatchesNestedObjects() {
        PolicyMatcher matcher = matcher(
                List.of(rule("user-1", INSTANCE, "/apps/*", "read", null, null)),
                List.of(), true);

        assertThat(matcher.enforce("user-1", INSTANCE, "/apps/portal/settings", "read",
                Map.of())).isTrue();
        assertThat(matcher.enforce("user-1", INSTANCE, "/users/portal", "read", Map.of()))
                .isFalse();
    }

    @Test
    void domainWildcardMatchesEveryDomain() {
        PolicyMatcher matcher = matcher(
                List.of(rule("user-1", "*", "/apps/portal", "read", null, null)),
                List.of(), true);

        assertThat(matcher.enforce("user-1", "app-2", "/apps/portal", "read", Map.of()))
                .isTrue();
    }

    @Test
    void denyOverridesAllowRegardlessOfOrder() {
        PolicyMatcher matcher = matcher(List.of(
                        rule("user-1", INSTANCE, "/apps/portal", "read", "allow", null),
                        rule("user-1", INSTANCE, "/apps/portal", "read", "deny", null)),
                List.of(), true);

        assertThat(matcher.enforce("user-1", INSTANCE, "/apps/portal", "read", Map.of()))
                .isFalse();
    }

    @Test
    void matchingRuleWithoutEffectAllows() {
        PolicyMatcher matcher = matcher(
                List.of(rule("user-1", INSTANCE, "/apps/portal", "read", null, null)),
                List.of(), true);

        assertThat(matcher.enforce("user-1", INSTANCE, "/apps/portal", "read", Map.of()))
                .isTrue();
    }

    @Test
    void roleInheritanceResolvesTransitiveRoles() {
        PolicyMatcher matcher = matcher(
                List.of(rule("role:viewer", INSTANCE, "/apps/portal", "read", null, null)),
                List.of(group("user-1", "role:editor", "*"),
                        group("role:editor", "role:viewer", "*")),
                true);

        assertThat(matcher.enforce("user-1", INSTANCE, "/apps/portal", "read", Map.of()))
                .isTrue();
    }

    @Test
    void cyclicRoleBindingsTerminate() {
        PolicyMatcher matcher = matcher(
                List.of(rule("role:a", INSTANCE, "/apps/portal", "read", null, null)),
                List.of(group("role:a", "role:b", "*"),
                        group("role:b", "role:a", "*")),
                true);

        assertThat(matcher.roles("role:a")).containsExactlyInAnyOrder("role:a", "role:b");
        assertThat(matcher.enforce("role:a", INSTANCE, "/apps/portal", "read", Map.of()))
                .isTrue();
    }

    @Test
    void roleBindingOutsideTheDomainDoesNotApply() {
        PolicyMatcher matcher = matcher(
                List.of(rule("role:viewer", INSTANCE, "/apps/portal", "read", null, null)),
                List.of(group("user-1", "role:viewer", "app-9")),
                true);

        assertThat(matcher.enforce("user-1", INSTANCE, "/apps/portal", "read", Map.of()))
                .isFalse();
    }

    @Test
    void conditionalRuleIsDeniedOutsideEnterpriseEdition() {
        PolicyMatcher matcher = matcher(
                List.of(rule("user-1", INSTANCE, "/apps/portal", "read", null, "true")),
                List.of(), false);

        assertThat(matcher.enforce("user-1", INSTANCE, "/apps/portal", "read", Map.of()))
                .isFalse();
    }

    @Test
    void listsObjectsAndActionsForSubjectRoles() {
        PolicyMatcher matcher = matcher(
                List.of(rule("role:viewer", INSTANCE, "/apps/portal", "read", null, null),
                        rule("role:viewer", INSTANCE, "/apps/report", "export", null, null)),
                List.of(group("user-1", "role:viewer", "*")),
                true);

        assertThat(matcher.objects("user-1", INSTANCE))
                .containsExactlyInAnyOrder("/apps/portal", "/apps/report");
        assertThat(matcher.actions("user-1", INSTANCE, "/apps/portal"))
                .containsExactly("read");
    }

    private static PolicyMatcher matcher(List<PolicyRule> permissions,
                                         List<PolicyRule> memberships, boolean enterprise) {
        return new PolicyMatcher(permissions, memberships, new ConditionEvaluator(enterprise));
    }

    private static PolicyRule rule(String subject, String domain, String object, String action,
                                   String effect, String condition) {
        return new PolicyRule("rule-" + subject + object + action, INSTANCE,
                PolicyRule.TYPE_PERMISSION, subject, domain, object, action, effect, null,
                condition, null, null);
    }

    private static PolicyRule group(String subject, String role, String domain) {
        return new PolicyRule("group-" + subject + role, INSTANCE, PolicyRule.TYPE_GROUPING,
                subject, role, domain, "", null, null, null, null, null);
    }
}