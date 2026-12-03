package cn.tolim.brainid.communal.authentication.core.web.interceptor;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthTokenService;
import cn.tolim.brainid.communal.authentication.core.session.SessionManager;
import cn.tolim.brainid.communal.authentication.core.web.AuthorizationUtils;
import cn.tolim.brainid.communal.core.config.ApplicationConfig;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.AsyncHandlerInterceptor;

@Component
public class PermissionInterceptor implements AsyncHandlerInterceptor {
    private static final Logger _logger = LoggerFactory.getLogger(PermissionInterceptor.class);
    @Autowired
    ApplicationConfig applicationConfig;

    @Autowired
    SessionManager sessionManager;

    @Autowired
    AuthTokenService authTokenService;

    boolean mgmt = false;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        _logger.trace("Permission Interceptor .");
        AuthorizationUtils.authenticate(request, authTokenService, sessionManager);
        SignPrincipal principal = AuthorizationUtils.getPrincipal();
        if (principal == null) {
            _logger.debug("No Authentication ... forward to /auth/entrypoint , request URI {}", request.getRequestURI());
            RequestDispatcher dispatcher = request.getRequestDispatcher("/auth/entrypoint");
            dispatcher.forward(request, response);
            return false;
        }

        // The management console requires an administrator; log out other users.
        if (this.mgmt && !principal.isRoleAdministrators()) {
            _logger.debug("Not ADMINISTRATORS Authentication .");
            RequestDispatcher dispatcher = request.getRequestDispatcher("/auth/entrypoint");
            dispatcher.forward(request, response);
            return false;
        }

        return true;
    }

    public void setMgmt(boolean mgmt) {
        this.mgmt = mgmt;
        _logger.debug("Permission for ADMINISTRATORS {}", this.mgmt);
    }

}
