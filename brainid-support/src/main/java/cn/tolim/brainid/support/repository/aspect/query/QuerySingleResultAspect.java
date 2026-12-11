package cn.tolim.brainid.support.repository.aspect.query;

import cn.tolim.brainid.support.i18n.Messages;
import jakarta.persistence.NoResultException;
import java.util.Optional;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.hibernate.NonUniqueResultException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.stereotype.Component;

@Aspect
@Component
public class QuerySingleResultAspect {

  private static final Logger log = LoggerFactory.getLogger(QuerySingleResultAspect.class);

  @Around(value = "@annotation(querySingleResult)", argNames = "joinPoint,querySingleResult")
  public Object handle(ProceedingJoinPoint joinPoint, QuerySingleResult querySingleResult)
      throws Throwable {
    MethodSignature signature = (MethodSignature) joinPoint.getSignature();
    String target = joinPoint.getTarget().getClass().getSimpleName();
    try {
      return joinPoint.proceed();
    } catch (EmptyResultDataAccessException | NoResultException e) {
      log.warn(Messages.get("log.support.repository.no_result", target, signature.getName()));
    } catch (NonUniqueResultException e) {
      log.error(
          Messages.get("log.support.repository.multiple_results", target, signature.getName()), e);
    }
    return Optional.class.equals(signature.getReturnType()) ? Optional.empty() : null;
  }
}
