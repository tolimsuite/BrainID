package cn.tolim.brainid.communal.authentication.core.web;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthTokenService;
import cn.tolim.brainid.communal.authentication.core.session.Session;
import cn.tolim.brainid.communal.authentication.core.session.SessionManager;
import cn.tolim.brainid.communal.core.http.AuthorizationHeaderUtils;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import com.nimbusds.jwt.SignedJWT;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;

import java.text.ParseException;

public class AuthorizationUtils {
    private static final Logger _logger = LoggerFactory.getLogger(AuthorizationUtils.class);

    public static void authenticateWithCookie(
            HttpServletRequest request,
            AuthTokenService authTokenService,
            SessionManager sessionManager
    ) throws ParseException {
        Cookie authCookie = WebContext.getCookie(request, BEARERTYPE.CONGRESS);
        if (authCookie != null) {
            String authorization = authCookie.getValue();
            _logger.trace("Try congress authenticate .");
            doJwtAuthenticate(BEARERTYPE.CONGRESS, authorization, authTokenService, sessionManager);
        } else {
            _logger.debug("cookie is null , clear authentication .");
            clearAuthentication();
        }
    }

    public static void authenticate(
            HttpServletRequest request,
            AuthTokenService authTokenService,
            SessionManager sessionManager
    ) throws ParseException {
        String authorization = AuthorizationHeaderUtils.resolveBearer(request);
        if (authorization != null) {
            _logger.trace("Try Authorization authenticate .");
            doJwtAuthenticate(BEARERTYPE.AUTHORIZATION, authorization, authTokenService, sessionManager);
        }

    }

    public static void doJwtAuthenticate(
            String bearerType,
            String authorization,
            AuthTokenService authTokenService,
            SessionManager sessionManager) throws ParseException {
        if (authTokenService.validateJwtToken(authorization)) {
            if (isNotAuthenticated()) {
                String sessionId = authTokenService.resolveJWTID(authorization);
                Session session = sessionManager.get(sessionId);
                if (session != null) {
                    setAuthentication(session.getAuthentication());
                    _logger.trace("{} Automatic authenticated .", bearerType);
                } else {
                    _logger.debug("Session timeout .");
                    clearAuthentication();
                }
            }
        } else {
            _logger.debug("Token invalidate .");
            clearAuthentication();
        }
    }

    public static Session getSession(SessionManager sessionManager, String authorization) throws ParseException {
        _logger.trace("get session by authorization {}", authorization);
        SignedJWT signedJWT = SignedJWT.parse(authorization);
        String sessionId = signedJWT.getJWTClaimsSet().getJWTID();
        _logger.trace("sessionId {}", sessionId);
        return sessionManager.get(sessionId);
    }

    public static Authentication getAuthentication() {
        Authentication authentication = (Authentication) getAuthentication(WebContext.getRequest());
        return authentication;
    }

    public static void setAuthentication(Authentication authentication) {
        WebContext.setAttribute(WebConstants.AUTHENTICATION, authentication);
    }

    public static Authentication getAuthentication(HttpServletRequest request) {
        Authentication authentication = (Authentication) request.getSession().getAttribute(WebConstants.AUTHENTICATION);
        return authentication;
    }

    public static void clearAuthentication() {
        WebContext.removeAttribute(WebConstants.AUTHENTICATION);
    }

    public static boolean isAuthenticated() {
        return getAuthentication() != null;
    }

    public static boolean isNotAuthenticated() {
        return !isAuthenticated();
    }

    public static SignPrincipal getPrincipal() {
        Authentication authentication = getAuthentication();
        return getPrincipal(authentication);
    }

    public static SignPrincipal getPrincipal(Authentication authentication) {
        return authentication == null ? null : (SignPrincipal) authentication.getPrincipal();
    }

    public static UserInfo getUserInfo(Authentication authentication) {
        UserInfo userInfo = null;
        SignPrincipal principal = getPrincipal(authentication);
        if (principal != null) {
            userInfo = principal.getUserInfo();
        }
        return userInfo;
    }

    public static UserInfo getUserInfo() {
        return getUserInfo(getAuthentication());
    }

    public static final class BEARERTYPE {

        public static final String CONGRESS = "congress";

        public static final String AUTHORIZATION = "Authorization";
    }

}
