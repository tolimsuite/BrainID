package cn.tolim.brainid.mgpt.security;

import cn.tolim.brainid.communal.core.api.ApiVersion;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.util.AntPathMatcher;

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
            "/actuator/health",
            "/error"
    };

    private ManagementPathPolicy() {
    }

    public static ManagementAccess accessFor(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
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
        if (path.equals("/swagger-ui.html")
                || path.equals("/doc.html")
                || MATCHER.match("/swagger-ui/**", path)
                || MATCHER.match("/swagger-ui/v3/api-docs/**", path)
                || MATCHER.match("/v3/api-docs/**", path)
                || MATCHER.match("/swagger-resources/**", path)
                || MATCHER.match("/webjars/**", path)
                || MATCHER.match("/actuator/**", path)) {
            return ManagementAccess.ADMIN;
        }
        return ManagementAccess.NONE;
    }
}
