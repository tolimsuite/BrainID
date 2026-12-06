package cn.tolim.brainid.communal.data.authorization;

import cn.tolim.brainid.communal.core.config.EditionConfig;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PolicyEngineTest {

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

    private InMemoryPolicyRepository repository;
    private InMemoryPolicyModelRepository modelRepository;
    private PolicyEngine engine;

    @BeforeEach
    void setUp() {
        repository = new InMemoryPolicyRepository();
        modelRepository = new InMemoryPolicyModelRepository();
        engine = new PolicyEngine(repository, modelRepository, new EditionConfig("community"));
    }

    @Test
    void instanceAdministratorRequiresTheInstitutionScope() {
        repository.add(grouping("user-1", PolicyEngine.INSTANCE_ADMIN_ROLE, INSTANCE));
        repository.add(grouping("user-2", PolicyEngine.INSTANCE_ADMIN_ROLE, "inst-2"));

        assertThat(engine.isInstanceAdmin(INSTANCE, "user-1")).isTrue();
        assertThat(engine.isInstanceAdmin(INSTANCE, "user-2")).isFalse();
        assertThat(engine.isInstanceAdmin(INSTANCE, "user-3")).isFalse();
    }

    @Test
    void consoleScopesCollectDomainValues() {
        repository.add(grouping("user-1", PolicyEngine.ORG_ADMIN_ROLE, "org-1"));
        repository.add(grouping("user-1", PolicyEngine.ORG_ADMIN_ROLE, "org-2"));
        repository.add(grouping("user-1", PolicyEngine.PROJECT_ADMIN_ROLE, "app-1"));

        assertThat(engine.orgAdminScopes(INSTANCE, "user-1"))
                .isEqualTo(Set.of("org-1", "org-2"));
        assertThat(engine.projectAdminScopes(INSTANCE, "user-1"))
                .isEqualTo(Set.of("app-1"));
    }

    @Test
    void writingRulesInvalidatesCachedPolicies() {
        assertThat(engine.isInstanceAdmin(INSTANCE, "user-1")).isFalse();

        engine.addRule(INSTANCE, PolicyDefinition.grouping("user-1",
                PolicyEngine.INSTANCE_ADMIN_ROLE, INSTANCE), "admin-1");

        assertThat(engine.isInstanceAdmin(INSTANCE, "user-1")).isTrue();
    }

    @Test
    void enforcingUsesPermissionAndGroupingRules() {
        repository.add(grouping("user-1", "role:viewer", "*"));
        repository.add(permission("role:viewer", "*", "/apps/portal", "read", null, null));

        assertThat(engine.enforce(INSTANCE, "user-1", INSTANCE, "/apps/portal", "read",
                Map.of())).isTrue();
    }

    @Test
    void organizationRulesApplyBeforeInstitutionRules() {
        repository.add(grouping("user-1", "role:org-viewer", "org-1"));
        repository.add(permission("role:org-viewer", "org-1", "app:app-1", "access", null, null));

        assertThat(engine.enforceForOrg(INSTANCE, "org-1", "user-1", "app:app-1", "access",
                Map.of())).isTrue();
        assertThat(engine.enforceForOrg(INSTANCE, "org-2", "user-1", "app:app-1", "access",
                Map.of())).isFalse();
    }

    @Test
    void institutionRulesRemainTheFallbackForOrganizationRequests() {
        repository.add(grouping("user-1", "role:member", INSTANCE));
        repository.add(permission("role:member", INSTANCE, "app:app-1", "access", null, null));

        assertThat(engine.enforceForOrg(INSTANCE, "org-1", "user-1", "app:app-1", "access",
                Map.of())).isTrue();
    }

    @Test
    void organizationDenyWinsOverInstitutionAllow() {
        repository.add(grouping("user-1", "role:member", INSTANCE));
        repository.add(grouping("user-1", "role:blocked", "org-1"));
        repository.add(permission("role:member", INSTANCE, "app:app-1", "access", null, null));
        repository.add(permission("role:blocked", "org-1", "app:app-1", "access", "deny", null));

        assertThat(engine.enforceForOrg(INSTANCE, "org-1", "user-1", "app:app-1", "access",
                Map.of())).isFalse();
        assertThat(engine.enforceForOrg(INSTANCE, "org-2", "user-1", "app:app-1", "access",
                Map.of())).isTrue();
    }

    @Test
    void institutionDenyWinsOverOrganizationAllow() {
        repository.add(grouping("user-1", "role:org-member", "org-1"));
        repository.add(grouping("user-1", "role:instance-blocked", INSTANCE));
        repository.add(permission("role:org-member", "org-1", "app:app-1", "access", null, null));
        repository.add(permission("role:instance-blocked", INSTANCE, "app:app-1", "access",
                "deny", null));

        assertThat(engine.enforceForOrg(INSTANCE, "org-1", "user-1", "app:app-1", "access",
                Map.of())).isFalse();
    }

    @Test
    void organizationRequestsWithoutAnOrganizationUseInstitutionRulesOnly() {
        repository.add(grouping("user-1", "role:member", INSTANCE));
        repository.add(permission("role:member", INSTANCE, "app:app-1", "access", null, null));

        assertThat(engine.enforceForOrg(INSTANCE, null, "user-1", "app:app-1", "access",
                Map.of())).isTrue();
    }

    @Test
    void decisionsReportDenyAllowAndUndefinedSeparately() {
        repository.add(grouping("user-1", "role:member", INSTANCE));
        repository.add(grouping("user-2", "role:blocked", "org-1"));
        repository.add(grouping("user-3", "role:member", INSTANCE));
        repository.add(permission("role:member", INSTANCE, "app:app-1", "access", null, null));
        repository.add(permission("role:blocked", "org-1", "app:app-1", "access", "deny", null));

        assertThat(engine.decideForOrg(INSTANCE, "org-1", "user-1", "app:app-1", "access",
                Map.of())).isEqualTo(PolicyMatcher.Decision.ALLOW);
        assertThat(engine.decideForOrg(INSTANCE, "org-1", "user-2", "app:app-1", "access",
                Map.of())).isEqualTo(PolicyMatcher.Decision.DENY);
        assertThat(engine.decideForOrg(INSTANCE, "org-1", "user-3", "app:app-9", "access",
                Map.of())).isEqualTo(PolicyMatcher.Decision.UNDEFINED);
    }

    @Test
    void conditionalRulesAreRejectedOutsideEnterpriseEdition() {
        PolicyDefinition definition = permissionDefinition("user-1", "*", "/apps/portal", "read",
                null, "#user.department == 'engineering'");

        assertThatThrownBy(() -> engine.addRule(INSTANCE, definition, "admin-1"))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("enterprise");
    }

    @Test
    void deletingUnknownRuleReportsNotFound() {
        assertThatThrownBy(() -> engine.deleteRule(INSTANCE, "missing"))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void invalidPolicyTypeIsRejected() {
        assertThatThrownBy(() -> engine.rules(INSTANCE, "x"))
                .isInstanceOf(ValidationException.class);
    }

    @Test
    void withoutAnEnabledModelEnforcementKeepsBuiltInMatching() {
        repository.add(permission("user-1", "*", "/apps/*", "read", null, null));

        assertThat(engine.enforce(INSTANCE, "user-1", INSTANCE, "/apps/portal/settings",
                "read", Map.of())).isTrue();
    }

    @Test
    void anEnabledDefaultModelDrivesEnforcement() {
        repository.add(permission("user-1", INSTANCE, "/apps/portal", "read", null, null));
        repository.add(permission("user-1", INSTANCE, "/apps/*", "read", null, null));
        modelRepository.add(model("model-1", PolicyModel.STATUS_ENABLED, true, EQUALITY_MODEL));

        assertThat(engine.enforce(INSTANCE, "user-1", INSTANCE, "/apps/portal", "read",
                Map.of())).isTrue();
        assertThat(engine.enforce(INSTANCE, "user-1", INSTANCE, "/apps/other", "read",
                Map.of())).isFalse();
    }

    @Test
    void anEnabledModelSupportsGroupingRules() {
        repository.add(grouping("user-1", "role:viewer", "*"));
        repository.add(permission("role:viewer", INSTANCE, "/apps/portal", "read", null, null));
        modelRepository.add(model("model-1", PolicyModel.STATUS_ENABLED, true, """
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
                """));

        assertThat(engine.enforce(INSTANCE, "user-1", INSTANCE, "/apps/portal", "read",
                Map.of())).isTrue();
        assertThat(engine.enforce(INSTANCE, "user-1", INSTANCE, "/apps/portal", "write",
                Map.of())).isFalse();
    }

    @Test
    void disabledOrNonDefaultModelsLeaveTheBuiltInMatcherInPlace() {
        repository.add(permission("user-1", "*", "/apps/*", "read", null, null));
        modelRepository.add(model("model-disabled", 0, true, EQUALITY_MODEL));
        modelRepository.add(model("model-secondary", PolicyModel.STATUS_ENABLED, false,
                EQUALITY_MODEL));

        assertThat(engine.enforce(INSTANCE, "user-1", INSTANCE, "/apps/portal/settings",
                "read", Map.of())).isTrue();
    }

    @Test
    void invalidatingClearsTheCachedModelLookup() {
        repository.add(permission("user-1", "*", "/apps/*", "read", null, null));
        assertThat(engine.enforce(INSTANCE, "user-1", INSTANCE, "/apps/portal/settings",
                "read", Map.of())).isTrue();

        modelRepository.add(model("model-1", PolicyModel.STATUS_ENABLED, true, EQUALITY_MODEL));
        assertThat(engine.enforce(INSTANCE, "user-1", INSTANCE, "/apps/portal/settings",
                "read", Map.of())).isTrue();

        engine.invalidate(INSTANCE);
        assertThat(engine.enforce(INSTANCE, "user-1", INSTANCE, "/apps/portal/settings",
                "read", Map.of())).isFalse();
    }

    @Test
    void anInvalidStoredDefaultModelFailsLoudly() {
        modelRepository.add(model("model-1", PolicyModel.STATUS_ENABLED, true, "not a model"));

        assertThatThrownBy(() -> engine.enforce(INSTANCE, "user-1", INSTANCE, "/apps/portal",
                "read", Map.of()))
                .isInstanceOfSatisfying(ValidationException.class, exception -> {
                    assertThat(exception.getCode()).isEqualTo("POLICY_MODEL_INVALID");
                    assertThat(exception.getMessage())
                            .contains("Default policy model model-1 is invalid");
                });
    }

    private static PolicyModel model(String id, int status, boolean isDefault, String modelText) {
        return new PolicyModel(id, INSTANCE, id, modelText, status, isDefault, "admin-1",
                null, null, null);
    }

    private static PolicyRule grouping(String subject, String role, String domain) {
        return new PolicyRule("group-" + subject + role + domain, INSTANCE,
                PolicyRule.TYPE_GROUPING, subject, role, domain, "", null, null, null, null,
                null);
    }

    private static PolicyRule permission(String subject, String domain, String object,
                                         String action, String effect, String condition) {
        return new PolicyRule("perm-" + subject + domain + object + action, INSTANCE,
                PolicyRule.TYPE_PERMISSION, subject, domain, object, action, effect, null,
                condition, null, null);
    }

    private static PolicyDefinition permissionDefinition(String subject, String domain,
                                                         String object, String action,
                                                         String effect, String condition) {
        return new PolicyDefinition(PolicyRule.TYPE_PERMISSION, subject, domain, object,
                action, effect, null, condition);
    }
}
