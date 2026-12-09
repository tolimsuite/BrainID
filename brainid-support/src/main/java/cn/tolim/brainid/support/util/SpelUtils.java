package cn.tolim.brainid.support.util;

import java.lang.reflect.Method;
import java.util.Objects;
import org.apache.commons.lang3.ArrayUtils;
import org.springframework.context.expression.MethodBasedEvaluationContext;
import org.springframework.core.DefaultParameterNameDiscoverer;
import org.springframework.core.ParameterNameDiscoverer;
import org.springframework.expression.EvaluationContext;
import org.springframework.expression.ParserContext;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.util.StringUtils;

public class SpelUtils {
  private static final SpelExpressionParser DEFAULT_PARSER = new SpelExpressionParser();

  public static String parser(Object obj, String spel, Method method, Object[] args) {
    return parser(obj, spel, method, args, DEFAULT_PARSER);
  }

  public static String parser(
      Object obj, String spel, Method method, Object[] args, SpelExpressionParser parser) {
    if (!StringUtils.hasText(spel)) {
      return "";
    }
    ParameterNameDiscoverer discoverer = new DefaultParameterNameDiscoverer();
    String[] parameterNames = discoverer.getParameterNames(method);
    if (ArrayUtils.isEmpty(parameterNames)) {
      return spel;
    }
    EvaluationContext context = new MethodBasedEvaluationContext(obj, method, args, discoverer);
    for (int i = 0; i < Objects.requireNonNull(parameterNames).length; i++) {
      context.setVariable(parameterNames[i], args[i]);
    }
    return parser
        .parseExpression(spel, ParserContext.TEMPLATE_EXPRESSION)
        .getValue(context, String.class);
  }
}
