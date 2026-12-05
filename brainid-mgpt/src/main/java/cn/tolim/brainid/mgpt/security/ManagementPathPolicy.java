package cn.tolim.brainid.mgpt.security;

import cn.tolim.brainid.communal.core.api.ApiVersion;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.util.AntPathMatcher;

import java.util.EnumSet;
import java.util.Set;

public final class ManagementPathPolicy {

    private static final AntPathMatcher MATCHER = new AntPathMatcher();
    private static final String API_PREFIX = ApiVersion.PREFIX;
    private static final String[] PUBLIC_PATHS = {
            API_PREFIX + "/login/get",
            API_PREFIX + "/login/signin",
            API_PREFIX + "/login/mfa",
            API_PREFIX + "/login/congress",
            API_PREFIX + "/login/captcha",
            API_PREFIX + "/captcha",
            API_PREFIX + "/auth/token/refresh",
            // Synchronizer webhooks authenticate with their own per-synchronizer token.
            API_PREFIX + "/config/synchronizers/*/events",
            "/actuator/health",
            "/error"
    };
    private static final String[] INSTANCE_PATHS = {
            API_PREFIX + "/config/**",
            API_PREFIX + "/apps/**",
            API_PREFIX + "/permissions/**",
            API_PREFIX + "/access/**",
            API_PREFIX + "/historys/**",
            API_PREFIX + "/file/**",
            API_PREFIX + "/accounts/**",
            API_PREFIX + "/dashboard",
            API_PREFIX + "/users/**",
            API_PREFIX + "/orgs/**",
            API_PREFIX + "/invitations/**",
            API_PREFIX + "/grants/**",
            API_PREFIX + "/policies/**"
    };
    private static final String[] ORGANIZATION_PATHS = {
            API_PREFIX + "/users/**",
            API_PREFIX + "/orgs/**",
            API_PREFIX + "/access/**",
            // Organization administrators manage the applications their organizations own.
            API_PREFIX + "/apps/**"
    };
    private static final String[] PROJECT_PATHS = {
            API_PREFIX + "/apps/**"
    };

    private ManagementPathPolicy() {
    }

    public static ManagementAccess accessFor(HttpServletRequest request) {
        String path = pathOf(request);
        for (String publicPath : PUBLIC_PATHS) {
            if (MATCHER.match(publicPath, path)) {
                return ManagementAccess.NONE;
            }
        }
        if (path.equals(API_PREFIX + "/logout")) {
            return ManagementAccess.AUTHENTICATED;
        }
        if (path.equals(API_PREFIX) || path.startsWith(API_PREFIX + "/")) {
            return ManagementAccess.ADMIN;
        }
        if (isApiDocumentation(path)) {
            return ManagementAccess.ADMIN;
        }
        return ManagementAccess.NONE;
    }

    public static Set<ManagementScope> scopesFor(HttpServletRequest request) {
        String path = pathOf(request);
        EnumSet<ManagementScope> scopes = EnumSet.noneOf(ManagementScope.class);
        if (isApiDocumentation(path) || matchesAny(INSTANCE_PATHS, path)) {
            scopes.add(ManagementScope.INSTANCE);
        }
        if (matchesAny(ORGANIZATION_PATHS, path)) {
            scopes.add(ManagementScope.ORGANIZATION);
        }
        if (matchesAny(PROJECT_PATHS, path)) {
            scopes.add(ManagementScope.PROJECT);
        }
        if (scopes.isEmpty()) {
            scopes.add(ManagementScope.INSTANCE);
        }
        return scopes;
    }

    private static String pathOf(HttpServletRequest request) {
        return request.getRequestURI().substring(request.getContextPath().length());
    }

    private static boolean matchesAny(String[] patterns, String path) {
        for (String pattern : patterns) {
            if (MATCHER.match(pattern, path)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isApiDocumentation(String path) {
        return path.equals("/swagger-ui.html")
                || path.equals("/doc.html")
                || MATCHER.match("/swagger-ui/**", path)
                || MATCHER.match("/swagger-ui/v3/api-docs/**", path)
                || MATCHER.match("/v3/api-docs/**", path)
                || MATCHER.match("/swagger-resources/**", path)
                || MATCHER.match("/webjars/**", path)
                || MATCHER.match("/actuator/**", path);
    }
}