package cn.tolim.brainid.core.security.aspect;

import java.lang.annotation.Annotation;
import java.lang.reflect.Method;

import cn.tolim.brainid.core.security.access.SecurityAccess;
import cn.tolim.brainid.core.security.annotation.RequiresPermission;
import cn.tolim.brainid.core.security.annotation.RequiresRole;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.aop.support.AopUtils;
import org.springframework.core.annotation.AnnotatedElementUtils;

@Aspect
public class PermissionAspect {

    private final SecurityAccess access;

    public PermissionAspect(SecurityAccess access) {
        this.access = access;
    }

    @Around("@annotation(cn.tolim.brainid.core.security.annotation.RequiresPermission)")
    public Object requirePermission(ProceedingJoinPoint joinPoint) throws Throwable {
        access.requirePermission(annotation(joinPoint, RequiresPermission.class).value());
        return joinPoint.proceed();
    }

    @Around("@annotation(cn.tolim.brainid.core.security.annotation.RequiresRole)")
    public Object requireRole(ProceedingJoinPoint joinPoint) throws Throwable {
        access.requireRole(annotation(joinPoint, RequiresRole.class).value());
        return joinPoint.proceed();
    }

    private static <A extends Annotation> A annotation(ProceedingJoinPoint joinPoint, Class<A> type) {
        Method method = ((MethodSignature) joinPoint.getSignature()).getMethod();
        A annotation = AnnotatedElementUtils.findMergedAnnotation(method, type);
        if (annotation != null) {
            return annotation;
        }
        Method targetMethod = AopUtils.getMostSpecificMethod(method, joinPoint.getTarget().getClass());
        annotation = AnnotatedElementUtils.findMergedAnnotation(targetMethod, type);
        if (annotation == null) {
            throw new IllegalStateException(type.getSimpleName() + " not found on " + targetMethod);
        }
        return annotation;
    }
}