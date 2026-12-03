package cn.tolim.brainid.communal.idempotent.contract;

import org.springframework.core.DefaultParameterNameDiscoverer;
import org.springframework.core.ParameterNameDiscoverer;
import org.springframework.expression.Expression;
import org.springframework.expression.ExpressionException;
import org.springframework.expression.ExpressionParser;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.expression.spel.support.StandardEvaluationContext;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;

public class IdempotentKeyResolver {

    private final ParameterNameDiscoverer parameterNameDiscoverer = new DefaultParameterNameDiscoverer();
    private final ExpressionParser expressionParser = new SpelExpressionParser();
    private final ConcurrentHashMap<String, Expression> expressionCache = new ConcurrentHashMap<>();

    public String resolveKey(Idempotent idempotent, Method method, Object[] args) {
        Map<String, Object> variables = new LinkedHashMap<>();
        String[] parameterNames = parameterNameDiscoverer.getParameterNames(method);
        for (int index = 0; index < args.length; index++) {
            String parameterName = parameterNames != null && index < parameterNames.length
                    ? parameterNames[index]
                    : "arg" + index;
            variables.put(parameterName, args[index]);
            variables.put("p" + index, args[index]);
        }
        return resolveKey(idempotent, method, variables);
    }

    public String resolveKey(Idempotent idempotent, Method method, Map<String, Object> variables) {
        String expressionText = idempotent.key();
        if (expressionText == null || expressionText.isBlank()) {
            return defaultKey(method, variables);
        }
        String key = evaluate(expressionText, method, variables);
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException(
                    "Idempotent key expression evaluated to blank for method " + method.toGenericString());
        }
        return key;
    }

    private String evaluate(String expressionText, Method method, Map<String, Object> variables) {
        StandardEvaluationContext context = new StandardEvaluationContext();
        variables.forEach(context::setVariable);
        context.setVariable("methodName", method.getName());
        context.setVariable("declaringClass", method.getDeclaringClass().getSimpleName());
        try {
            Expression expression = expressionCache.computeIfAbsent(
                    expressionText, expressionParser::parseExpression);
            Object value = expression.getValue(context);
            return value == null ? null : render(value);
        } catch (ExpressionException exception) {
            throw new IllegalArgumentException(
                    "Invalid idempotent key expression '" + expressionText
                            + "' for method " + method.toGenericString(),
                    exception);
        }
    }

    private String defaultKey(Method method, Map<String, Object> variables) {
        StringBuilder content = new StringBuilder(method.getDeclaringClass().getName())
                .append('#')
                .append(method.getName())
                .append('(');
        for (Class<?> parameterType : method.getParameterTypes()) {
            content.append(parameterType.getName()).append(',');
        }
        content.append(')');
        new TreeMap<>(variables).forEach((name, value) ->
                content.append('|').append(name).append('=').append(render(value)));
        return method.getDeclaringClass().getName() + "#" + method.getName()
                + ":" + Integer.toHexString(content.toString().hashCode());
    }

    private String render(Object value) {
        if (value == null) {
            return "null";
        }
        if (value.getClass().isArray()) {
            return Arrays.deepToString(new Object[]{value});
        }
        return String.valueOf(value);
    }
}
