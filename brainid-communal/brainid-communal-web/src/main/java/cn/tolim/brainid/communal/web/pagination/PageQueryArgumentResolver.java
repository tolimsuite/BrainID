package cn.tolim.brainid.communal.web.pagination;

import cn.tolim.brainid.communal.core.page.PageQuery;
import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

public final class PageQueryArgumentResolver implements HandlerMethodArgumentResolver {

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return PageQuery.class.equals(parameter.getParameterType());
    }

    @Override
    public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
            NativeWebRequest webRequest, WebDataBinderFactory binderFactory) {
        Integer page = parse(webRequest, "page", parameter);
        Integer size = parse(webRequest, "size", parameter);
        if (page != null && page < 1) {
            throw mismatch(page, "page", parameter);
        }
        if (size != null && size < 1) {
            throw mismatch(size, "size", parameter);
        }
        return PageQuery.of(page, size);
    }

    private static Integer parse(NativeWebRequest webRequest, String name, MethodParameter parameter) {
        String raw = webRequest.getParameter(name);
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return Integer.valueOf(raw.strip());
        } catch (NumberFormatException e) {
            throw mismatch(raw, name, parameter);
        }
    }

    private static MethodArgumentTypeMismatchException mismatch(Object value, String name, MethodParameter parameter) {
        return new MethodArgumentTypeMismatchException(value, Integer.class, name, parameter, null);
    }
}