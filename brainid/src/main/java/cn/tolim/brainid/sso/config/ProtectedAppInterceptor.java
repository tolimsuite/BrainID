package cn.tolim.brainid.sso.config;

import cn.tolim.brainid.communal.authentication.core.web.AuthorizationUtils;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.protocol.authorize.access.ProtectedAppGuard;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

public class ProtectedAppInterceptor implements HandlerInterceptor {

    private static final String AUTHZ_PREFIX = ApiVersion.PREFIX + "/authz/";
    private static final String PROTECTED_PREFIX = AUTHZ_PREFIX + "protected";

    private final AppsService appsService;

    public ProtectedAppInterceptor(AppsService appsService) {
        this.appsService = appsService;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws IOException {
        if (!"GET".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String path = request.getRequestURI().substring(request.getContextPath().length());
        if (!path.startsWith(AUTHZ_PREFIX) || path.startsWith(PROTECTED_PREFIX)) {
            return true;
        }
        UserInfo user = AuthorizationUtils.getUserInfo();
        if (user == null || user.getProtectedAppsMap().isEmpty()) {
            return true;
        }
        String appId = resolveProtectedAppId(path.substring(AUTHZ_PREFIX.length()), user.getInstId());
        if (appId == null || !ProtectedAppGuard.isProtected(user, appId)
                || ProtectedAppGuard.isValidated(appId)) {
            return true;
        }
        String target = ApiVersion.PREFIX + "/authz/" + appId;
        String redirect = AUTHZ_PREFIX + "protected/forward?appId="
                + URLEncoder.encode(appId, StandardCharsets.UTF_8)
                + "&redirect_uri=" + URLEncoder.encode(target, StandardCharsets.UTF_8);
        response.sendRedirect(redirect);
        return false;
    }

    String resolveProtectedAppId(String pathAfterAuthz, String instId) {
        for (String segment : pathAfterAuthz.split("/")) {
            if (segment.isBlank()) {
                continue;
            }
            Apps app = appsService.get(segment, true);
            if (app != null && Objects.equals(app.getInstId(), instId)) {
                return segment;
            }
        }
        return null;
    }
}