package cn.tolim.brainid.platform.sdk.servlet;

import jakarta.servlet.http.HttpServletRequest;

import java.util.ArrayList;
import java.util.List;

public final class BrainIdPermissionRules implements BrainIdPermissionResolver {

    private final List<Rule> rules;

    private BrainIdPermissionRules(List<Rule> rules) {
        this.rules = List.copyOf(rules);
    }

    public static Builder builder() {
        return new Builder();
    }

    @Override
    public String permissionCode(HttpServletRequest request) {
        String path = path(request);
        for (Rule rule : rules) {
            if (rule.matches(request.getMethod(), path)) {
                return rule.permissionCode();
            }
        }
        return null;
    }

    private static String path(HttpServletRequest request) {
        String requestUri = request.getRequestURI();
        String contextPath = request.getContextPath();
        if (contextPath == null || contextPath.isEmpty()) {
            return requestUri;
        }
        return requestUri.substring(contextPath.length());
    }

    private record Rule(String method, String pathPattern, String permissionCode) {

        boolean matches(String requestMethod, String path) {
            if (!"*".equals(method)
                    && !method.equalsIgnoreCase(requestMethod)) {
                return false;
            }
            return BrainIdPathPattern.matches(pathPattern, path);
        }
    }

    public static final class Builder {

        private final List<Rule> rules = new ArrayList<>();

        private Builder() {
        }

        public Builder rule(String method, String pathPattern, String permissionCode) {
            if (method == null || method.isBlank()) {
                throw new IllegalArgumentException("method is required");
            }
            if (pathPattern == null || !pathPattern.startsWith("/")) {
                throw new IllegalArgumentException("pathPattern must start with /");
            }
            if (permissionCode == null || permissionCode.isBlank()) {
                throw new IllegalArgumentException("permissionCode is required");
            }
            rules.add(new Rule(method, pathPattern, permissionCode));
            return this;
        }

        public BrainIdPermissionRules build() {
            return new BrainIdPermissionRules(rules);
        }
    }
}
