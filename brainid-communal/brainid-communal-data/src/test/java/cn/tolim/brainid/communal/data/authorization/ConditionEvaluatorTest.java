package cn.tolim.brainid.communal.data.authorization;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ConditionEvaluatorTest {

    @Test
    void communityEditionDeniesEveryCondition() {
        ConditionEvaluator evaluator = new ConditionEvaluator(false);

        assertThat(evaluator.evaluate("true", Map.of())).isEqualTo(ConditionResult.DENY);
    }

    @Test
    void enterpriseEditionAllowsTrueExpression() {
        ConditionEvaluator evaluator = new ConditionEvaluator(true);
        Map<String, Object> context = Map.of("user", Map.of("department", "engineering"));

        assertThat(evaluator.evaluate("#user.department == 'engineering'", context))
                .isEqualTo(ConditionResult.ALLOW);
    }

    @Test
    void enterpriseEditionSkipsFalseExpression() {
        ConditionEvaluator evaluator = new ConditionEvaluator(true);
        Map<String, Object> context = Map.of("user", Map.of("department", "sales"));

        assertThat(evaluator.evaluate("#user.department == 'engineering'", context))
                .isEqualTo(ConditionResult.SKIP);
    }

    @Test
    void invalidExpressionIsDenied() {
        ConditionEvaluator evaluator = new ConditionEvaluator(true);

        assertThat(evaluator.evaluate("#user.department ==", Map.of()))
                .isEqualTo(ConditionResult.DENY);
    }

    @Test
    void undefinedVariableEvaluatesToNullInsteadOfFailing() {
        ConditionEvaluator evaluator = new ConditionEvaluator(true);

        assertThat(evaluator.evaluate("#missing == 'x'", Map.of()))
                .isEqualTo(ConditionResult.SKIP);
    }

    @Test
    void missingContextVariablesEvaluateAsEmptyMaps() {
        ConditionEvaluator evaluator = new ConditionEvaluator(true);

        assertThat(evaluator.evaluate("#env['anything'] == null", Map.of()))
                .isEqualTo(ConditionResult.ALLOW);
    }

    @Test
    void typeReferencesAreDenied() {
        ConditionEvaluator evaluator = new ConditionEvaluator(true);

        assertThat(evaluator.evaluate(
                "T(java.lang.Runtime).getRuntime().exec('id')", Map.of()))
                .isEqualTo(ConditionResult.DENY);
    }

    @Test
    void beanReferencesAreDenied() {
        ConditionEvaluator evaluator = new ConditionEvaluator(true);

        assertThat(evaluator.evaluate("@systemProperties['java.version'] != null", Map.of()))
                .isEqualTo(ConditionResult.DENY);
    }

    @Test
    void methodInvocationOnValuesIsDenied() {
        ConditionEvaluator evaluator = new ConditionEvaluator(true);

        assertThat(evaluator.evaluate("'x'.getClass().forName('java.lang.Runtime')",
                Map.of()))
                .isEqualTo(ConditionResult.DENY);
    }

    @Test
    void indexAssignmentIsDenied() {
        ConditionEvaluator evaluator = new ConditionEvaluator(true);
        Map<String, Object> context = Map.of("user", new java.util.HashMap<String, Object>());

        assertThat(evaluator.evaluate("#user['role'] = 'admin'", context))
                .isEqualTo(ConditionResult.DENY);
    }
}