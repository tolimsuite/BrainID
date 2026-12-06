package cn.tolim.brainid.communal.data.authorization;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PolicyModelMatcherTest {

    private static final String INSTANCE = "inst-1";

    private static final String EQUALITY_MODEL = """
            [request_definition]
            r = sub, obj, act

            [policy_definition]
            p = sub, obj, act

            [policy_effect]
            e = some(where (p.eft == allow))

            [matchers]
            m = r.sub == p.sub && r.obj == p.obj && r.act == p.act
            """;

    private static final String GROUPING_MODEL = """
            [request_definition]
            r = sub, obj, act

            [policy_definition]
            p = sub, obj, act

            [role_definition]
            g = _, _

            [policy_effect]
            e = some(where (p.eft == allow))

            [matchers]
            m = (g(r.sub, p.sub) || r.sub == p.sub) && r.obj == p.obj && r.act == p.act
            """;

    @Test
    void equalityMatcherAllowsOnlyTheExactTriple() {
        PolicyModelMatcher matcher = matcher(EQUALITY_MODEL,
                List.of(rule("user-1", INSTANCE, "/apps/portal", "read", null, null)),
                List.of());

        assertThat(matcher.decide("user-1", INSTANCE, "/apps/portal", "read"))
                .isEqualTo(PolicyMatcher.Decision.ALLOW);
        assertThat(matcher.decide("user-1", INSTANCE, "/apps/portal", "write"))
                .isEqualTo(PolicyMatcher.Decision.UNDEFINED);
    }

    @Test
    void wildcardRulesDoNotMatchUnderTheEqualitySubset() {
        PolicyModelMatcher matcher = matcher(EQUALITY_MODEL,
                List.of(rule("user-1", "*", "/apps/*", "read", null, null)),
                List.of());

        assertThat(matcher.decide("user-1", INSTANCE, "/apps/portal", "read"))
                .isEqualTo(PolicyMatcher.Decision.UNDEFINED);
    }

    @Test
    void denyEffectWinsOverAllow() {
        PolicyModelMatcher matcher = matcher(EQUALITY_MODEL,
                List.of(rule("user-1", INSTANCE, "/apps/portal", "read", "allow", null),
                        rule("user-1", INSTANCE, "/apps/portal", "read", "deny", null)),
                List.of());

        assertThat(matcher.decide("user-1", INSTANCE, "/apps/portal", "read"))
                .isEqualTo(PolicyMatcher.Decision.DENY);
    }

    @Test
    void groupingResolvesRolesWithinTheDomain() {
        PolicyModelMatcher matcher = matcher(GROUPING_MODEL,
                List.of(rule("role:viewer", INSTANCE, "/apps/portal", "read", null, null)),
                List.of(group("user-1", "role:viewer", "*")));

        assertThat(matcher.decide("user-1", INSTANCE, "/apps/portal", "read"))
                .isEqualTo(PolicyMatcher.Decision.ALLOW);
    }

    @Test
    void groupingModelStillRequiresTheObjectAndAction() {
        PolicyModelMatcher matcher = matcher(GROUPING_MODEL,
                List.of(rule("role:viewer", INSTANCE, "/apps/portal", "read", null, null)),
                List.of(group("user-1", "role:viewer", "*")));

        assertThat(matcher.decide("user-1", INSTANCE, "/apps/portal", "write"))
                .isEqualTo(PolicyMatcher.Decision.UNDEFINED);
    }

    @Test
    void groupingOutsideTheDomainDoesNotGrantTheRole() {
        PolicyModelMatcher matcher = matcher(GROUPING_MODEL,
                List.of(rule("role:viewer", INSTANCE, "/apps/portal", "read", null, null)),
                List.of(group("user-1", "role:viewer", "app-9")));

        assertThat(matcher.decide("user-1", INSTANCE, "/apps/portal", "read"))
                .isEqualTo(PolicyMatcher.Decision.UNDEFINED);
    }

    @Test
    void conditionalRulesStayOutsideTheModelSubset() {
        PolicyModelMatcher matcher = matcher(EQUALITY_MODEL,
                List.of(rule("user-1", INSTANCE, "/apps/portal", "read", null, "true")),
                List.of());

        assertThat(matcher.decide("user-1", INSTANCE, "/apps/portal", "read"))
                .isEqualTo(PolicyMatcher.Decision.UNDEFINED);
    }

    @Test
    void matchersReferencingAnEmptySecondaryPolicyNeverMatch() {
        PolicyModelMatcher matcher = matcher("""
                [request_definition]
                r = sub, obj, act

                [policy_definition]
                p = sub, obj, act
                p2 = sub, obj, act

                [policy_effect]
                e = some(where (p.eft == allow))

                [matchers]
                m = r.sub == p2.sub && r.obj == p.obj && r.act == p.act
                """,
                List.of(rule("user-1", INSTANCE, "/apps/portal", "read", null, null)),
                List.of());

        assertThat(matcher.decide("user-1", INSTANCE, "/apps/portal", "read"))
                .isEqualTo(PolicyMatcher.Decision.UNDEFINED);
    }

    private static PolicyModelMatcher matcher(String modelText, List<PolicyRule> permissions,
                                              List<PolicyRule> memberships) {
        return new PolicyModelMatcher(PolicyModelValidator.validate(modelText), permissions,
                memberships);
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