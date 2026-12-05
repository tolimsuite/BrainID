package cn.tolim.brainid.sso.uc;

import cn.tolim.brainid.communal.authentication.core.jwt.AuthTokenService;
import cn.tolim.brainid.communal.authentication.core.session.SessionManager;
import cn.tolim.brainid.communal.authentication.core.web.AuthorizationUtils;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.text.ParseException;

@Component
public class UcAuthenticationInterceptor implements HandlerInterceptor {

    private final AuthTokenService authTokenService;
    private final SessionManager sessionManager;

    public UcAuthenticationInterceptor(AuthTokenService authTokenService,
                                       SessionManager sessionManager) {
        this.authTokenService = authTokenService;
        this.sessionManager = sessionManager;
    }

    @Override
    public boolean preHandle(HttpServletRequest request,
                             HttpServletResponse response,
                             Object handler) throws ParseException {
        AuthorizationUtils.authenticate(request, authTokenService, sessionManager);
        if (AuthorizationUtils.getPrincipal() == null) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            return false;
        }
        return true;
    }
}