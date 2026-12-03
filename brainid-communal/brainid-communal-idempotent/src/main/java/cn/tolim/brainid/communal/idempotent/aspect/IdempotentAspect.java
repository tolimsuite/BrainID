package cn.tolim.brainid.communal.idempotent.aspect;

import cn.tolim.brainid.communal.idempotent.config.IdempotentProperties;
import cn.tolim.brainid.communal.idempotent.contract.Idempotent;
import cn.tolim.brainid.communal.idempotent.contract.IdempotentException;
import cn.tolim.brainid.communal.idempotent.contract.IdempotentKeyResolver;
import cn.tolim.brainid.communal.idempotent.contract.IdempotentType;
import cn.tolim.brainid.communal.idempotent.store.IdempotentStore;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.aop.support.AopUtils;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.lang.reflect.Method;

@Aspect
public class IdempotentAspect {

    private final IdempotentStore idempotentStore;
    private final IdempotentProperties properties;
    private final IdempotentKeyResolver keyResolver;

    public IdempotentAspect(IdempotentStore idempotentStore, IdempotentProperties properties) {
        this(idempotentStore, properties, new IdempotentKeyResolver());
    }

    public IdempotentAspect(
            IdempotentStore idempotentStore,
            IdempotentProperties properties,
            IdempotentKeyResolver keyResolver) {
        this.idempotentStore = idempotentStore;
        this.properties = properties;
        this.keyResolver = keyResolver;
    }

    @Around("@annotation(cn.tolim.brainid.communal.idempotent.contract.Idempotent)")
    public Object around(ProceedingJoinPoint joinPoint) throws Throwable {
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        Method method = AopUtils.getMostSpecificMethod(signature.getMethod(), joinPoint.getTarget().getClass());
        Idempotent idempotent = AnnotatedElementUtils.findMergedAnnotation(method, Idempotent.class);
        if (idempotent == null) {
            idempotent = AnnotatedElementUtils.findMergedAnnotation(signature.getMethod(), Idempotent.class);
        }
        if (idempotent == null) {
            return joinPoint.proceed();
        }
        if (idempotent.type() == IdempotentType.REQUEST && handledByMvcInterceptor(method)) {
            return joinPoint.proceed();
        }
        String keyPrefix = idempotent.type() == IdempotentType.MQ ? "mq:" : "request:";
        String key = properties.getKeyPrefix() + keyPrefix
                + keyResolver.resolveKey(idempotent, method, joinPoint.getArgs());
        if (!idempotentStore.tryAcquire(key, timeoutSeconds(idempotent))) {
            throw new IdempotentException(idempotent.message());
        }
        return joinPoint.proceed();
    }

    private long timeoutSeconds(Idempotent idempotent) {
        return idempotent.timeout() > 0 ? idempotent.timeout() : properties.getDefaultTimeout();
    }

    private boolean handledByMvcInterceptor(Method method) {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        if (attributes instanceof ServletRequestAttributes servletRequestAttributes) {
            return Boolean.TRUE.equals(servletRequestAttributes.getRequest()
                    .getAttribute(IdempotentInterceptor.handledAttribute(method)));
        }
        return false;
    }
}
