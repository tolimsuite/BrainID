package cn.tolim.brainid.communal.security.pat;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.core.http.AuthorizationHeaderUtils;
import cn.tolim.brainid.communal.data.account.service.LoginService;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.communal.data.machine.PersonalAccessToken;
import cn.tolim.brainid.communal.data.machine.PersonalAccessTokenService;
import cn.tolim.brainid.communal.data.risk.RiskProblemWriter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Order(Ordered.HIGHEST_PRECEDENCE + 20)
public class PersonalAccessTokenAuthenticationFilter extends OncePerRequestFilter {

    public static final String AUTHENTICATED_ATTRIBUTE = "brainid.pat.authenticated";

    public static final String SCOPES_ATTRIBUTE = "brainid.pat.scopes";

    public static final String USER_ID_ATTRIBUTE = "brainid.pat.userId";

    private static final String BEARER_PREFIX = "Bearer ";

    private static final String SCOPE_READ = "read";

    private static final String SCOPE_WRITE = "write";

    private static final Set<String> READ_METHODS = Set.of("GET", "HEAD", "OPTIONS");

    // Protocol endpoints authenticate clients, so a personal token must never supply a user identity there.
    private static final List<String> PROTOCOL_PATHS = List.of(
            ApiVersion.PREFIX + "/authz/oauth/v20",
            ApiVersion.PREFIX + "/oauth2",
            ApiVersion.PREFIX + "/connect");

    private final PersonalAccessTokenService tokenService;

    private final UserInfoService userInfoService;

    private final LoginService loginService;

    public PersonalAccessTokenAuthenticationFilter(PersonalAccessTokenService tokenService,
                                                   UserInfoService userInfoService,
                                                   LoginService loginService) {
        this.tokenService = tokenService;
        this.userInfoService = userInfoService;
        this.loginService = loginService;
    }

    public static boolean isAuthenticated(HttpServletRequest request) {
        return Boolean.TRUE.equals(request.getAttribute(AUTHENTICATED_ATTRIBUTE));
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        if (!path.startsWith(ApiVersion.PREFIX)) {
            return true;
        }
        return PROTOCOL_PATHS.stream().anyMatch(path::startsWith);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String presented = bearerToken(request);
        if (presented == null || !presented.startsWith(PersonalAccessTokenService.TOKEN_PREFIX)) {
            filterChain.doFilter(request, response);
            return;
        }
        PersonalAccessToken token = tokenService.verify(presented).orElse(null);
        UserInfo user = token == null ? null : activeUser(token);
        if (user == null) {
            reject(response);
            return;
        }
        String requiredScope = requiredScope(request.getMethod());
        if (!permits(token, requiredScope)) {
            rejectScope(response, requiredScope);
            return;
        }
        Set<GrantedAuthority> authorities = loginService.grantAuthority(user);
        SignPrincipal principal = new SignPrincipal(user);
        principal.setGrantedAuthority(authorities);
        principal.setAuthenticated(true);
        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(principal, null, authorities);
        SecurityContextHolder.getContext().setAuthentication(authentication);
        // Downstream interceptors read the identity from the session, so store it without the request context.
        request.getSession().setAttribute(WebConstants.AUTHENTICATION, authentication);
        request.setAttribute(AUTHENTICATED_ATTRIBUTE, Boolean.TRUE);
        request.setAttribute(SCOPES_ATTRIBUTE, PersonalAccessTokenService.scopesOf(token));
        request.setAttribute(USER_ID_ATTRIBUTE, user.getId());
        // Hide the personal token from downstream JWT re-authentication, which would clear this identity.
        filterChain.doFilter(new BearerStrippedRequest(request), response);
    }

    private static String requiredScope(String method) {
        return READ_METHODS.contains(method.toUpperCase(Locale.ROOT)) ? SCOPE_READ : SCOPE_WRITE;
    }

    private static boolean permits(PersonalAccessToken token, String requiredScope) {
        List<String> scopes = PersonalAccessTokenService.scopesOf(token);
        // A token without scopes keeps the historical full-access semantics.
        return scopes.isEmpty() || scopes.contains(requiredScope);
    }

    private UserInfo activeUser(PersonalAccessToken token) {
        UserInfo user = userInfoService.findById(token.userId());
        if (user == null || !token.instId().equals(user.getInstId())) {
            return null;
        }
        if (user.getStatus() != ConstsStatus.ACTIVE || user.getIsLocked() == ConstsStatus.LOCK) {
            return null;
        }
        return user;
    }

    private static String bearerToken(HttpServletRequest request) {
        String authorization = request.getHeader(AuthorizationHeaderUtils.HEADER_Authorization);
        if (isBlank(authorization)) {
            authorization = request.getHeader(AuthorizationHeaderUtils.HEADER_authorization);
        }
        if (isBlank(authorization)
                || !authorization.regionMatches(true, 0, BEARER_PREFIX, 0, BEARER_PREFIX.length())) {
            return null;
        }
        return authorization.substring(BEARER_PREFIX.length()).trim();
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static void reject(HttpServletResponse response) throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer error=\"invalid_token\"");
    }

    private static void rejectScope(HttpServletResponse response, String requiredScope)
            throws IOException {
        RiskProblemWriter.write(response, HttpStatus.FORBIDDEN, "FORBIDDEN",
                "The personal access token lacks the required scope: " + requiredScope, null);
    }

    private static final class BearerStrippedRequest extends HttpServletRequestWrapper {

        private BearerStrippedRequest(HttpServletRequest request) {
            super(request);
        }

        @Override
        public String getHeader(String name) {
            return isAuthorization(name) ? null : super.getHeader(name);
        }

        @Override
        public Enumeration<String> getHeaders(String name) {
            return isAuthorization(name)
                    ? Collections.emptyEnumeration() : super.getHeaders(name);
        }

        private static boolean isAuthorization(String name) {
            return AuthorizationHeaderUtils.HEADER_Authorization.equalsIgnoreCase(name);
        }
    }
}