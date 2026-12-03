package cn.tolim.brainid.communal.authentication.core.web.aspect;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.web.AuthorizationUtils;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import org.aspectj.lang.reflect.MethodSignature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.ClassUtils;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.util.Collection;
import java.util.Map;

@Aspect
@Component
public class InjectInstAspect {
    static final String INSTID_FIELD = "instId";
    private static final Logger _logger = LoggerFactory.getLogger(InjectInstAspect.class);

    @Pointcut("@annotation(cn.tolim.brainid.communal.authentication.core.annotation.InjectInst)")
    public void injectInstMethods() {
    }

    @Around("injectInstMethods()")
    public Object injectInst(ProceedingJoinPoint joinPoint) throws Throwable {
        try {
            MethodSignature signature = (MethodSignature) joinPoint.getSignature();
            Method method = signature.getMethod();
            Object[] args = joinPoint.getArgs();
            Parameter[] parameters = method.getParameters();
            for (int i = 0; i < parameters.length; i++) {
                Parameter parameter = parameters[i];
                Object arg = args[i];
                Class<?> parameterType = parameter.getType();
                if (ClassUtils.isPrimitiveOrWrapper(parameterType)
                        || Collection.class.isAssignableFrom(parameterType)
                        || Map.class.isAssignableFrom(parameterType)
                        || parameterType.isArray()) {
                    continue;
                }
                try {
                    if (arg != null) {
                        Field field = parameterType.getDeclaredField(INSTID_FIELD);
                        if (field != null) {
                            field.setAccessible(true);
                            SignPrincipal principal = AuthorizationUtils.getPrincipal();
                            field.set(arg, principal.getInstId());
                        }
                    }
                } catch (NoSuchFieldException | IllegalAccessException e) {
                    _logger.trace("Field '{}' not found or inaccessible in parameter type: {}", INSTID_FIELD, parameterType.getName());
                }
            }
            return joinPoint.proceed();
        } finally {

        }
    }

}
