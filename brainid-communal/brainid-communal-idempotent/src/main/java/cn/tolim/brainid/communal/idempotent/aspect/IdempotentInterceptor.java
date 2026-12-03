package cn.tolim.brainid.communal.idempotent.aspect;

import cn.tolim.brainid.communal.idempotent.config.IdempotentProperties;
import cn.tolim.brainid.communal.idempotent.contract.Idempotent;
import cn.tolim.brainid.communal.idempotent.contract.IdempotentKeyResolver;
import cn.tolim.brainid.communal.idempotent.contract.IdempotentType;
import cn.tolim.brainid.communal.idempotent.store.IdempotentStore;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.DefaultParameterNameDiscoverer;
import org.springframework.core.ParameterNameDiscoverer;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;

import java.io.IOException;
import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

public class IdempotentInterceptor implements HandlerInterceptor {

    private final IdempotentStore idempotentStore;
    private final IdempotentProperties properties;
    private final IdempotentKeyResolver keyResolver;
    private final ParameterNameDiscoverer parameterNameDiscoverer = new DefaultParameterNameDiscoverer();

    public IdempotentInterceptor(IdempotentStore idempotentStore, IdempotentProperties properties) {
        this(idempotentStore, properties, new IdempotentKeyResolver());
    }

    public IdempotentInterceptor(
            IdempotentStore idempotentStore,
            IdempotentProperties properties,
            IdempotentKeyResolver keyResolver) {
        this.idempotentStore = idempotentStore;
        this.properties = properties;
        this.keyResolver = keyResolver;
    }

    static String handledAttribute(Method method) {
        return IdempotentInterceptor.class.getName() + ":handled:" + method.toGenericString();
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws IOException {
        if (!(handler instanceof HandlerMethod handlerMethod)) {
            return true;
        }
        Idempotent idempotent = handlerMethod.getMethodAnnotation(Idempotent.class);
        if (idempotent == null || idempotent.type() != IdempotentType.REQUEST) {
            return true;
        }
        Method method = handlerMethod.getMethod();
        request.setAttribute(handledAttribute(method), Boolean.TRUE);
        String key = properties.getKeyPrefix() + "request:"
                + keyResolver.resolveKey(idempotent, method, requestVariables(request, method));
        if (!idempotentStore.tryAcquire(key, timeoutSeconds(idempotent))) {
            writeConflict(response, idempotent.message());
            return false;
        }
        return true;
    }

    private Map<String, Object> requestVariables(HttpServletRequest request, Method method) {
        Map<String, Object> variables = new LinkedHashMap<>();
        Object pathVariables = request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE);
        if (pathVariables instanceof Map<?, ?> map) {
            map.forEach((name, value) -> variables.put(String.valueOf(name), value));
        }
        request.getParameterMap().forEach((name, values) ->
                variables.put(name, values.length == 1 ? values[0] : values));
        String[] parameterNames = parameterNameDiscoverer.getParameterNames(method);
        Parameter[] parameters = method.getParameters();
        for (int index = 0; index < parameters.length; index++) {
            String parameterName = parameterNames != null && index < parameterNames.length
                    ? parameterNames[index]
                    : "arg" + index;
            Parameter parameter = parameters[index];
            String externalName = externalName(parameter, parameterName);
            Object value = lookupValue(request, pathVariables, parameter, externalName);
            if (value != null) {
                variables.putIfAbsent(parameterName, value);
                variables.putIfAbsent(externalName, value);
            }
        }
        return variables;
    }

    private String externalName(Parameter parameter, String parameterName) {
        RequestParam requestParam = parameter.getAnnotation(RequestParam.class);
        if (requestParam != null) {
            return annotationName(requestParam.name(), requestParam.value(), parameterName);
        }
        PathVariable pathVariable = parameter.getAnnotation(PathVariable.class);
        if (pathVariable != null) {
            return annotationName(pathVariable.name(), pathVariable.value(), parameterName);
        }
        RequestHeader requestHeader = parameter.getAnnotation(RequestHeader.class);
        if (requestHeader != null) {
            return annotationName(requestHeader.name(), requestHeader.value(), parameterName);
        }
        return parameterName;
    }

    private String annotationName(String name, String value, String fallback) {
        if (name != null && !name.isBlank()) {
            return name;
        }
        if (value != null && !value.isBlank()) {
            return value;
        }
        return fallback;
    }

    private Object lookupValue(
            HttpServletRequest request,
            Object pathVariables,
            Parameter parameter,
            String externalName) {
        if (parameter.isAnnotationPresent(PathVariable.class)) {
            return pathVariable(pathVariables, externalName);
        }
        if (parameter.isAnnotationPresent(RequestHeader.class)) {
            return request.getHeader(externalName);
        }
        String[] values = request.getParameterValues(externalName);
        if (values != null) {
            return values.length == 1 ? values[0] : values;
        }
        return pathVariable(pathVariables, externalName);
    }

    private Object pathVariable(Object pathVariables, String name) {
        if (pathVariables instanceof Map<?, ?> map) {
            return map.get(name);
        }
        return null;
    }

    private long timeoutSeconds(Idempotent idempotent) {
        return idempotent.timeout() > 0 ? idempotent.timeout() : properties.getDefaultTimeout();
    }

    private void writeConflict(HttpServletResponse response, String message) throws IOException {
        response.setStatus(HttpStatus.CONFLICT.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(
                "{\"code\":" + HttpStatus.CONFLICT.value()
                        + ",\"message\":\"" + escapeJson(message) + "\"}");
    }

    private String escapeJson(String value) {
        return value.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\r", "\\r")
                .replace("\n", "\\n")
                .replace("\t", "\\t");
    }
}
