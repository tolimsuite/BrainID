package cn.tolim.brainid.sso.kerberos;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthJwt;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthTokenService;
import cn.tolim.brainid.communal.core.config.ApplicationConfig;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

public final class KerberosSpnegoFilter extends OncePerRequestFilter {

    private static final Logger _logger = LoggerFactory.getLogger(KerberosSpnegoFilter.class);
    private static final String NEGOTIATE_SCHEME = "Negotiate";

    private final KerberosProperties properties;
    private final KerberosLoginService loginService;
    private final AuthTokenService authTokenService;
    private final ApplicationConfig applicationConfig;

    public KerberosSpnegoFilter(KerberosProperties properties, KerberosLoginService loginService,
                                AuthTokenService authTokenService,
                                ApplicationConfig applicationConfig) {
        this.properties = properties;
        this.loginService = loginService;
        this.authTokenService = authTokenService;
        this.applicationConfig = applicationConfig;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        if (hasAuthenticatedSession(request)) {
            filterChain.doFilter(request, response);
            return;
        }
        String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (!isNegotiate(authorization)) {
            if (properties.challenge()) {
                challenge(response);
            } else {
                filterChain.doFilter(request, response);
            }
            return;
        }
        byte[] token = decodeToken(authorization);
        if (token == null) {
            reject(request, response, "the Negotiate token is malformed");
            return;
        }
        Authentication authentication;
        try {
            authentication = authenticate(request, response, token);
        } catch (KerberosTicketException | KerberosLoginException exception) {
            reject(request, response, exception.getMessage());
            return;
        }
        if (authentication.getPrincipal() instanceof SignPrincipal principal
                && principal.getTwoFactor() > 0) {
            stepUp(request, response, authentication, principal);
            return;
        }
        filterChain.doFilter(request, response);
    }

    // The ticket is only half complete here; the sign-in app must collect the second factor first.
    private void stepUp(HttpServletRequest request, HttpServletResponse response,
                        Authentication authentication, SignPrincipal principal) throws IOException {
        AuthJwt authJwt = authTokenService.genAuthJwt(authentication);
        String target = request.getRequestURI()
                + (request.getQueryString() == null ? "" : "?" + request.getQueryString());
        String location = applicationConfig.getFrontendUri() + "/login/mfa?stepUpToken="
                + urlEncode(authJwt.getToken()) + "&stepUpTwoFactor=" + principal.getTwoFactor()
                + "&redirect=" + urlEncode(target);
        response.sendRedirect(location);
    }

    private static String urlEncode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    // The ticket factory reads the current exchange from WebContext, which servlet filters must bind themselves.
    private Authentication authenticate(HttpServletRequest request, HttpServletResponse response,
                                        byte[] token) {
        ServletRequestAttributes attributes = new ServletRequestAttributes(request, response);
        RequestContextHolder.setRequestAttributes(attributes);
        try {
            return loginService.authenticate(token);
        } finally {
            RequestContextHolder.resetRequestAttributes();
        }
    }

    // Browsers repeat Negotiate on every intranet request, and one session must serve all of them.
    private static boolean hasAuthenticatedSession(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        return session != null && session.getAttribute(WebConstants.AUTHENTICATION) != null;
    }

    private static boolean isNegotiate(String authorization) {
        if (authorization == null || !authorization.regionMatches(true, 0, NEGOTIATE_SCHEME, 0,
                NEGOTIATE_SCHEME.length())) {
            return false;
        }
        return authorization.length() == NEGOTIATE_SCHEME.length()
                || Character.isWhitespace(authorization.charAt(NEGOTIATE_SCHEME.length()));
    }

    private static byte[] decodeToken(String authorization) {
        String encoded = authorization.substring(NEGOTIATE_SCHEME.length()).trim();
        if (encoded.isEmpty()) {
            return null;
        }
        try {
            return Base64.getDecoder().decode(encoded);
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    private static void reject(HttpServletRequest request, HttpServletResponse response,
                               String reason) {
        _logger.info("Kerberos sign-in rejected for {}: {}", request.getRequestURI(), reason);
        challenge(response);
    }

    private static void challenge(HttpServletResponse response) {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, NEGOTIATE_SCHEME);
    }
}