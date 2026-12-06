package cn.tolim.brainid.communal.data.authorization;

import cn.tolim.brainid.communal.core.error.ValidationException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PolicyModelValidatorTest {

    private static final String SUPPORTED_MODEL = """
            [request_definition]
            r = sub, obj, act

            [policy_definition]
            p = sub, obj, act

            [policy_effect]
            e = some(where (p.eft == allow))

            [matchers]
            m = r.sub == p.sub && r.obj == p.obj && r.act == p.act
            """;

    @Test
    void acceptsTheSupportedSubset() {
        PolicyModelDefinition definition = PolicyModelValidator.validate(SUPPORTED_MODEL);

        assertThat(definition.policyTypes()).containsExactly("p");
        assertThat(definition.grouping()).isFalse();
        assertThat(definition.matcher()).isNotNull();
    }

    @Test
    void acceptsGroupingAndASecondaryPolicyDefinition() {
        PolicyModelDefinition definition = PolicyModelValidator.validate("""
                [request_definition]
                r = sub, obj, act

                [policy_definition]
                p = sub, obj, act
                p2 = sub, obj, act, eft

                [role_definition]
                g = _, _

                [policy_effect]
                e = some(where (p.eft == allow))

                [matchers]
                m = (g(r.sub, p.sub) || r.sub == p.sub) && r.obj == p.obj && r.act == p.act
                """);

        assertThat(definition.policyTypes()).containsExactly("p", "p2");
        assertThat(definition.grouping()).isTrue();
    }

    @Test
    void acceptsAComparisonWithThePolicyFieldOnTheLeft() {
        PolicyModelDefinition definition = PolicyModelValidator.validate(SUPPORTED_MODEL
                .replace("m = r.sub == p.sub && r.obj == p.obj && r.act == p.act",
                        "m = p.sub == r.sub && r.obj == p.obj && r.act == p.act"));

        assertThat(definition.matcher()).isNotNull();
    }

    @Test
    void acceptsAnEffectWithCompactedWhitespace() {
        PolicyModelDefinition definition = PolicyModelValidator.validate(SUPPORTED_MODEL
                .replace("e = some(where (p.eft == allow))",
                        "e = some(where(p.eft==allow))"));

        assertThat(definition.matcher()).isNotNull();
    }

    @Test
    void rejectsAnUnknownSection() {
        assertRejected(SUPPORTED_MODEL + "\n[custom]\nx = y\n",
                "Unsupported policy model section: [custom]");
    }

    @Test
    void rejectsAnUnsupportedEffect() {
        assertRejected(SUPPORTED_MODEL.replace("e = some(where (p.eft == allow))",
                "e = some(where (p.eft == deny))"), "Policy effect must be");
    }

    @Test
    void rejectsAModelWithoutMatchers() {
        assertRejected("""
                [request_definition]
                r = sub, obj, act

                [policy_definition]
                p = sub, obj, act

                [policy_effect]
                e = some(where (p.eft == allow))
                """, "Policy model must declare [matchers]");
    }

    @Test
    void rejectsExtraRequestFields() {
        assertRejected(SUPPORTED_MODEL.replace("r = sub, obj, act",
                "r = sub, dom, obj, act"), "r must be sub, obj, act");
    }

    @Test
    void rejectsExtraPolicyFields() {
        assertRejected(SUPPORTED_MODEL.replace("p = sub, obj, act",
                "p = sub, dom, obj, act"), "must be sub, obj, act or sub, obj, act, eft");
    }

    @Test
    void rejectsRequestFieldsOutsideTheSubset() {
        assertRejected(SUPPORTED_MODEL.replace("m = r.sub == p.sub",
                "m = r.dom == p.sub"), "Unsupported request field r.dom");
    }

    @Test
    void rejectsPolicyReferencesWithoutADeclaration() {
        assertRejected(SUPPORTED_MODEL.replace("m = r.sub == p.sub",
                "m = r.sub == p2.sub"),
                "Unsupported policy model reference p2");
    }

    @Test
    void rejectsTheEffectFieldInsideTheMatcher() {
        assertRejected(SUPPORTED_MODEL
                        .replace("p = sub, obj, act", "p = sub, obj, act, eft")
                        .replace("m = r.sub == p.sub", "m = r.sub == p.eft"),
                "Unsupported policy field p.eft");
    }

    @Test
    void rejectsArbitraryCodeInTheMatcher() {
        assertRejected(SUPPORTED_MODEL.replace("m = r.sub == p.sub && r.obj == p.obj "
                        + "&& r.act == p.act",
                "m = r.sub == p.sub && T(java.lang.Runtime).getRuntime()"),
                "Unsupported policy model reference T");
    }

    @Test
    void rejectsStringLiteralsInComparisons() {
        assertRejected(SUPPORTED_MODEL.replace("m = r.sub == p.sub",
                "m = r.sub == \"root\""), "Unsupported policy model matcher syntax");
    }

    @Test
    void rejectsTrailingContentInTheMatcher() {
        assertRejected(SUPPORTED_MODEL.replace("r.act == p.act",
                "r.act == p.act # note"), "Unsupported policy model matcher syntax");
        assertRejected(SUPPORTED_MODEL.replace("r.act == p.act", "r.act == p.act &&"),
                "Unsupported policy model matcher syntax");
    }

    @Test
    void rejectsGroupingWithoutARoleDefinition() {
        assertRejected(SUPPORTED_MODEL.replace("m = r.sub == p.sub",
                "m = g(r.sub, p.sub)"),
                "Matcher uses g but [role_definition] does not declare g");
    }

    @Test
    void rejectsAnUnsupportedGroupingDefinition() {
        assertRejected(SUPPORTED_MODEL
                        + "\n[role_definition]\ng = _, _, _\n",
                "[role_definition] must define g = _, _");
    }

    @Test
    void rejectsDuplicateKeys() {
        assertRejected(SUPPORTED_MODEL.replace("r = sub, obj, act",
                "r = sub, obj, act\nr = sub, obj, act"), "Duplicate policy model key r");
    }

    @Test
    void rejectsBlankModelText() {
        assertRejected("   ", "Policy model text is required");
    }

    private static void assertRejected(String modelText, String messagePart) {
        assertThatThrownBy(() -> PolicyModelValidator.validate(modelText))
                .isInstanceOfSatisfying(ValidationException.class, exception -> {
                    assertThat(exception.getCode()).isEqualTo("POLICY_MODEL_INVALID");
                    assertThat(exception.getMessage()).contains(messagePart);
                });
    }
}