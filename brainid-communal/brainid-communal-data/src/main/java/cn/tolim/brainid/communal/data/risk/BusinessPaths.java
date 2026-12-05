package cn.tolim.brainid.communal.data.risk;

import cn.tolim.brainid.communal.core.api.ApiVersion;
import jakarta.servlet.http.HttpServletRequest;

import java.util.List;

public final class BusinessPaths {

    private static final List<String> EXEMPT_PREFIXES = List.of(
            "/actuator",
            "/v3/api-docs",
            "/swagger-ui");

    private BusinessPaths() {
    }

    public static String path(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String contextPath = request.getContextPath();
        if (!contextPath.isEmpty() && uri.startsWith(contextPath)) {
            return uri.substring(contextPath.length());
        }
        return uri;
    }

    public static String resourcePath(String path) {
        if (!path.startsWith(ApiVersion.PREFIX)) {
            return path;
        }
        String rest = path.substring(ApiVersion.PREFIX.length());
        return rest.isEmpty() ? "/" : rest;
    }

    public static boolean isBusinessPath(String path) {
        return path.equals(ApiVersion.PREFIX) || path.startsWith(ApiVersion.PREFIX + "/");
    }

    public static boolean isExempt(String path) {
        return EXEMPT_PREFIXES.stream().anyMatch(path::startsWith);
    }
}