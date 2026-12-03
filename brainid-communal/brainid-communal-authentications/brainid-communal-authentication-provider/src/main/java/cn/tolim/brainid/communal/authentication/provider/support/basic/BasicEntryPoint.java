package cn.tolim.brainid.communal.authentication.provider.support.basic;

import cn.tolim.brainid.communal.authentication.core.LoginCredential;
import cn.tolim.brainid.communal.authentication.provider.AbstractAuthenticationProvider;
import cn.tolim.brainid.communal.authentication.provider.AbstractAuthenticationProvider.AuthType;
import cn.tolim.brainid.communal.core.constant.auth.ConstsLoginType;
import cn.tolim.brainid.communal.core.http.AuthorizationHeader;
import cn.tolim.brainid.communal.core.http.AuthorizationHeaderUtils;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.servlet.AsyncHandlerInterceptor;

public class BasicEntryPoint implements AsyncHandlerInterceptor {
    private static final Logger _logger = LoggerFactory.getLogger(BasicEntryPoint.class);

    boolean enable;

    @Autowired
    @Qualifier("authenticationProvider")
    AbstractAuthenticationProvider authenticationProvider;
    String[] skipRequestURI = {
            "/oauth/v20/token",
            "/oauth/v10a/request_token",
            "/oauth/v10a/access_token"
    };

    public BasicEntryPoint() {

    }

    public BasicEntryPoint(boolean enable) {
        super();
        this.enable = enable;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {

        if (!enable) {
            return true;
        }
        String requestPath = request.getServletPath();
        _logger.debug("HttpHeader Login Start ...");
        _logger.info("Request url : " + request.getRequestURL());
        _logger.info("Request URI : " + request.getRequestURI());
        _logger.info("Request ContextPath : " + request.getContextPath());
        _logger.info("Request ServletPath : " + request.getServletPath());
        _logger.debug("RequestSessionId : " + request.getRequestedSessionId());
        _logger.debug("isRequestedSessionIdValid : " + request.isRequestedSessionIdValid());
        _logger.debug("getSession : " + request.getSession(false));

        for (int i = 0; i < skipRequestURI.length; i++) {
            if (skipRequestURI[i].indexOf(requestPath) > -1) {
                _logger.info("skip uri : " + requestPath);
                return true;
            }
        }

        if (request.getSession(false) == null) {
            _logger.info("recreate new session .");
            request.getSession(true);
        }
        String basicCredential = request.getHeader(AuthorizationHeaderUtils.HEADER_Authorization);
        _logger.info("getSession.getId : " + request.getSession().getId());

        _logger.info("Authorization : " + basicCredential);

        if (basicCredential == null || "".equals(basicCredential)) {
            _logger.info("Authentication fail header Authorization is null . ");
            return false;
        }

        AuthorizationHeader headerCredential = null;

        if (AuthorizationHeaderUtils.isBasic(basicCredential)) {
            headerCredential = AuthorizationHeaderUtils.resolve(basicCredential);
        } else {
            return false;
        }
        if (headerCredential.getUsername() == null || "".equals(headerCredential.getUsername())) {
            _logger.info("Authentication fail username is null . ");
            return false;
        }
        if (headerCredential.getCredential() == null || "".equals(headerCredential.getCredential())) {
            _logger.info("Authentication fail password is null . ");
            return false;
        }

        boolean isAuthenticated = false;

        if (SecurityContextHolder.getContext().getAuthentication() == null) {
            _logger.info("Security Authentication  is  null .");
            isAuthenticated = false;
        } else {
            _logger.info("Security Authentication   not null . ");
            UsernamePasswordAuthenticationToken authenticationToken = (UsernamePasswordAuthenticationToken) SecurityContextHolder.getContext().getAuthentication();
            String lastSessionUserName = authenticationToken.getPrincipal().toString();
            _logger.info("Authentication Principal : " + lastSessionUserName);
            if (lastSessionUserName != null && !lastSessionUserName.equals(headerCredential.getUsername())) {
                isAuthenticated = false;
            } else {
                isAuthenticated = true;
            }
        }

        if (!isAuthenticated) {
            LoginCredential loginCredential = new LoginCredential(
                    headerCredential.getUsername(),
                    headerCredential.getCredential(),
                    ConstsLoginType.BASIC);
            loginCredential.setAuthType(AuthType.NORMAL);
            authenticationProvider.authenticate(loginCredential);
            _logger.info("Authentication  " + headerCredential.getUsername() + " successful .");
        }

        return true;
    }

    public void setEnable(boolean enable) {
        this.enable = enable;
    }

}
