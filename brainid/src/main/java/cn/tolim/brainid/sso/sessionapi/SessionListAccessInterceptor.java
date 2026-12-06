package cn.tolim.brainid.sso.sessionapi;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthTokenService;
import cn.tolim.brainid.communal.authentication.core.session.SessionManager;
import cn.tolim.brainid.communal.authentication.core.web.AuthorizationUtils;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.text.ParseException;

@Component
public class SessionListAccessInterceptor implements HandlerInterceptor {

    static final String LIST_PATH = ApiVersion.PREFIX + "/session";

    private final AuthTokenService authTokenService;
    private final SessionManager sessionManager;

    public SessionListAccessInterceptor(AuthTokenService authTokenService,
                                        SessionManager sessionManager) {
        this.authTokenService = authTokenService;
        this.sessionManager = sessionManager;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response,
                             Object handler) throws ParseException {
        // Only the collection read is privileged; create and item operations guard themselves.
        boolean collectionRead = ("GET".equals(request.getMethod())
                || "HEAD".equals(request.getMethod())) && LIST_PATH.equals(path(request));
        if (!collectionRead) {
            return true;
        }
        AuthorizationUtils.authenticate(request, authTokenService, sessionManager);
        Authentication authentication =
                (Authentication) request.getSession().getAttribute(WebConstants.AUTHENTICATION);
        SignPrincipal principal = AuthorizationUtils.getPrincipal(authentication);
        if (principal == null) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            return false;
        }
        if (!principal.isRoleAdministrators()) {
            throw new AccessDeniedException("Administrator role required to list sessions");
        }
        return true;
    }

    private static String path(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String contextPath = request.getContextPath();
        return contextPath.isEmpty() ? uri : uri.substring(contextPath.length());
    }
}