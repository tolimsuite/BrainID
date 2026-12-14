package cn.tolim.brainid.audit.annotation;

import static cn.tolim.brainid.audit.event.AuditEventPublish.getActor;
import static cn.tolim.brainid.support.constant.BrainIdConstants.COLON;

import cn.tolim.brainid.audit.context.AuditContext;
import cn.tolim.brainid.audit.entity.Actor;
import cn.tolim.brainid.audit.enums.EventStatus;
import cn.tolim.brainid.audit.event.AuditEventPublish;
import cn.tolim.brainid.support.result.ApiRestResult;
import cn.tolim.brainid.support.util.JsonUtils;
import jakarta.validation.ConstraintViolationException;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import lombok.AllArgsConstructor;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationContext;
import org.springframework.context.expression.BeanFactoryResolver;
import org.springframework.core.DefaultParameterNameDiscoverer;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.expression.spel.support.StandardEvaluationContext;
import org.springframework.stereotype.Component;

@Component
@Aspect
@AllArgsConstructor
public class AuditAspect {

  private final Logger logger = LoggerFactory.getLogger(AuditAspect.class);

  private static final String ACTOR = "actor";

  private static final String RESULT = "result";
  private static final String METHOD = "method";
  private static final String ARGS = "args";
  private static final String P = "p";
  private static final String ERROR = "error";

  @SuppressWarnings("AlibabaMethodTooLong")
  @Around(value = "@annotation(audit)", argNames = "pjp,audit")
  public Object around(ProceedingJoinPoint pjp, Audit audit) throws Throwable {
    try {
      return audit(pjp, audit);
    } finally {
      AuditContext.removeAuditContext();
    }
  }

  @SuppressWarnings("AlibabaMethodTooLong")
  private Object audit(ProceedingJoinPoint pjp, Audit audit) throws Throwable {
    boolean success = true;
    Object[] parameter;
    String result = "";
    StandardEvaluationContext context = new StandardEvaluationContext();
    context.setRootObject(new AuditExpressionRoot());
    context.setBeanResolver(new BeanFactoryResolver(applicationContext));
    MethodSignature signature = (MethodSignature) pjp.getSignature();
    String[] parameterNames = parameterNameDiscoverer.getParameterNames(signature.getMethod());
    Map<String, Object> parameterMap = new HashMap<>();
    if (parameterNames != null && parameterNames.length > 0) {

      parameter = pjp.getArgs();
      for (int i = 0; i < parameter.length; i++) {
        if (ObjectUtils.isNotEmpty(parameter[i])) {
          context.setVariable(METHOD, signature.getMethod());
          context.setVariable(ARGS, pjp.getArgs());

          context.setVariable(parameterNames[i], parameter[i]);

          context.setVariable(P + i, parameter[i]);
          parameterMap.put(parameterNames[i], parameter[i]);
        }
      }
    }
    Object proceed;
    Actor actor = getActor();
    try {
      proceed = pjp.proceed();

      context.setVariable(RESULT, proceed);
    } catch (Throwable e) {
      success = false;
      context.setVariable(ERROR, e);
      throw e;
    } finally {

      Object content = null;
      if (StringUtils.isNoneBlank(audit.content())) {
        content = spelExpressionParser.parseExpression(audit.content()).getValue(context);
        if (!Objects.isNull(content)) {
          try {
            content = audit.type().getDesc() + COLON + JsonUtils.writeValueAsString(content);
          } catch (Exception e) {
            content = audit.type().getDesc() + COLON + content;
          }
        }

        if (!Objects.isNull(content) && StringUtils.isNoneBlank(AuditContext.getContent())) {
          content =
              content
                  + ","
                  + spelExpressionParser
                      .parseExpression(AuditContext.getContent())
                      .getValue(context);
        }
      }

      if (Objects.isNull(content) && StringUtils.isNoneBlank(AuditContext.getContent())) {
        content = audit.type().getDesc() + COLON + AuditContext.getContent();
      }
      if (Objects.isNull(content) && StringUtils.isBlank(AuditContext.getContent())) {
        content = audit.type().getDesc();
      }
      content = (content == null) ? "" : content.toString();

      Object resultObject = spelExpressionParser.parseExpression("#" + RESULT).getValue(context);
      if (!Objects.isNull(resultObject)) {
        try {
          if (resultObject instanceof ApiRestResult) {
            success = ((ApiRestResult<?>) resultObject).getSuccess();
          }
          result = JsonUtils.writeValueAsString(resultObject);
        } catch (Exception e) {
          result = resultObject.toString();
        }
      }

      if (!success) {
        Object error = spelExpressionParser.parseExpression("#" + ERROR).getValue(context);
        if (!Objects.isNull(error)) {
          if (error instanceof ConstraintViolationException) {
            result = ((ConstraintViolationException) error).getMessage();
          } else {
            result = JsonUtils.writeValueAsString(error);
          }
        }
      }
      auditEventPublish.publish(
          audit.type(),
          parameterMap,
          content.toString(),
          AuditContext.getTarget(),
          result,
          success ? EventStatus.SUCCESS : EventStatus.FAIL,
          actor);
    }

    return proceed;
  }

  private final SpelExpressionParser spelExpressionParser = new SpelExpressionParser();

  private final DefaultParameterNameDiscoverer parameterNameDiscoverer =
      new DefaultParameterNameDiscoverer();

  private final ApplicationContext applicationContext;

  private final AuditEventPublish auditEventPublish;
}
