package cn.tolim.brainid.communal.data.authorization;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.expression.ExpressionException;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.expression.spel.support.DataBindingPropertyAccessor;
import org.springframework.expression.spel.support.MapAccessor;
import org.springframework.expression.spel.support.SimpleEvaluationContext;

import java.util.Map;

public final class ConditionEvaluator {

    private static final Logger LOGGER = LoggerFactory.getLogger(ConditionEvaluator.class);

    private static final SpelExpressionParser PARSER = new SpelExpressionParser();

    private static final Map<String, Object> EMPTY_CONTEXT = Map.of();

    private final boolean enterprise;

    public ConditionEvaluator(boolean enterprise) {
        this.enterprise = enterprise;
    }

    public ConditionResult evaluate(String expression, Map<String, Object> context) {
        if (!enterprise) {
            return ConditionResult.DENY;
        }
        try {
            SimpleEvaluationContext evaluationContext = SimpleEvaluationContext
                    .forPropertyAccessors(new MapAccessor(false),
                            DataBindingPropertyAccessor.forReadOnlyAccess())
                    .withAssignmentDisabled()
                    .build();
            evaluationContext.setVariable("user", variable(context, "user"));
            evaluationContext.setVariable("org", variable(context, "org"));
            evaluationContext.setVariable("app", variable(context, "app"));
            evaluationContext.setVariable("resource", variable(context, "resource"));
            evaluationContext.setVariable("action", variable(context, "action"));
            evaluationContext.setVariable("env", variable(context, "env"));
            Boolean result = PARSER.parseExpression(expression)
                    .getValue(evaluationContext, Boolean.class);
            return Boolean.TRUE.equals(result)
                    ? ConditionResult.ALLOW
                    : ConditionResult.SKIP;
        } catch (ExpressionException exception) {
            LOGGER.debug("Policy condition failed to evaluate: expression={}, reason={}",
                    expression, exception.getMessage());
            return ConditionResult.DENY;
        }
    }

    private static Object variable(Map<String, Object> context, String name) {
        if (context == null) {
            return EMPTY_CONTEXT;
        }
        Object value = context.get(name);
        return value == null ? EMPTY_CONTEXT : value;
    }
}