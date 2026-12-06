package cn.tolim.brainid.platform.sdk.servlet;

import cn.tolim.brainid.platform.sdk.client.BrainIdOidcException;
import cn.tolim.brainid.platform.sdk.oidc.OidcRandom;
import cn.tolim.brainid.platform.sdk.oidc.Pkce;
import cn.tolim.brainid.platform.sdk.oidc.model.OidcAuthorizationRequest;
import cn.tolim.brainid.platform.sdk.oidc.model.OidcIdToken;
import cn.tolim.brainid.platform.sdk.oidc.model.OidcTokenSet;
import cn.tolim.brainid.platform.sdk.oidc.model.OidcUserInfo;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.io.Serializable;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class BrainIdOAuthFilter implements Filter {

    private static final Logger LOGGER = Logger.getLogger(BrainIdOAuthFilter.class.getName());

    private final BrainIdOAuthConfiguration configuration;

    public BrainIdOAuthFilter(BrainIdOAuthConfiguration configuration) {
        if (configuration == null) {
            throw new IllegalArgumentException("configuration is required");
        }
        this.configuration = configuration;
    }

    public BrainIdOAuthConfiguration configuration() {
        return configuration;
    }

    @Override
    public void doFilter(
            ServletRequest servletRequest,
            ServletResponse servletResponse,
            FilterChain chain) throws IOException, ServletException {
        if (!(servletRequest instanceof HttpServletRequest request)
                || !(servletResponse instanceof HttpServletResponse response)) {
            chain.doFilter(servletRequest, servletResponse);
            return;
        }
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            chain.doFilter(request, response);
            return;
        }

        String path = path(request);
        if (isExcluded(path)) {
            chain.doFilter(request, response);
            return;
        }
        if (path.equals(configuration.loginPath())) {
            startLogin(request, response, returnUrl(request));
            return;
        }
        if (path.equals(configuration.callbackPath())) {
            handleCallback(request, response);
            return;
        }
        if (path.equals(configuration.logoutPath())) {
            handleLogout(request, response);
            return;
        }

        BrainIdOAuthSession session = session(request);
        if (session == null) {
            unauthenticated(request, response);
            return;
        }
        if (session.isAccessTokenExpired(
                configuration.clock(), configuration.refreshSkew())) {
            session = refresh(request, response, session);
            if (session == null) {
                return;
            }
        }
        request.setAttribute(BrainIdOAuthContext.SESSION_ATTRIBUTE, session);
        chain.doFilter(request, response);
    }

    private void startLogin(
            HttpServletRequest request,
            HttpServletResponse response,
            String returnUrl) throws IOException {
        String state = OidcRandom.state();
        String nonce = OidcRandom.nonce();
        String codeVerifier = Pkce.generateCodeVerifier();
        OidcAuthorizationRequest authorization = OidcAuthorizationRequest
                .builder(configuration.redirectUri())
                .state(state)
                .nonce(nonce)
                .codeVerifier(codeVerifier)
                .scopes(configuration.scopes())
                .build();
        String authorizationUrl = configuration.oidc()
                .authorizationUrl(authorization);
        HttpSession httpSession = request.getSession(true);
        httpSession.setAttribute(
                BrainIdOAuthContext.LOGIN_STATE_ATTRIBUTE,
                new LoginState(state, nonce, codeVerifier, returnUrl));
        noStore(response);
        response.sendRedirect(authorizationUrl);
    }

    private void handleCallback(
            HttpServletRequest request,
            HttpServletResponse response) throws IOException {
        HttpSession httpSession = request.getSession(false);
        LoginState loginState = loginState(httpSession);
        String error = request.getParameter("error");
        if (error != null && !error.isBlank()) {
            clearLoginState(httpSession);
            response.sendError(
                    "access_denied".equals(error) ? 403 : 401,
                    "BrainID login failed");
            return;
        }

        String code = request.getParameter("code");
        String state = request.getParameter("state");
        if (loginState == null
                || code == null || code.isBlank()
                || !stateMatches(loginState.state(), state)) {
            clearLoginState(httpSession);
            response.sendError(400, "Invalid BrainID callback");
            return;
        }
        clearLoginState(httpSession);

        try {
            OidcTokenSet tokens = configuration.oidc().exchangeCode(
                    code, loginState.codeVerifier(), configuration.redirectUri());
            OidcIdToken idToken = configuration.oidc()
                    .verifyIdToken(tokens.idToken(), loginState.nonce());
            OidcUserInfo userInfo = configuration.oidc()
                    .userInfo(tokens.accessToken());

            BrainIdOAuthSession session = new BrainIdOAuthSession(
                    firstNonBlank(userInfo.userId(), idToken.subject()),
                    firstNonBlank(userInfo.username(), idToken.subject()),
                    userInfo.displayName(),
                    userInfo.email(),
                    userInfo.institution(),
                    userInfo.departmentId(),
                    userInfo.sessionId(),
                    tokens.accessToken(),
                    tokens.tokenType(),
                    tokens.refreshToken(),
                    tokens.idToken(),
                    tokens.scope(),
                    tokens.expiresAt());

            if (httpSession != null) {
                httpSession.invalidate();
            }
            request.getSession(true).setAttribute(
                    BrainIdOAuthContext.SESSION_ATTRIBUTE, session);
            noStore(response);
            response.sendRedirect(redirectPath(
                    request,
                    safeReturnUrl(
                            loginState.returnUrl(),
                            configuration.defaultReturnPath())));
        } catch (BrainIdOidcException exception) {
            clearSession(request);
            response.sendError(
                    loginFailureStatus(exception), "BrainID login failed");
        }
    }

    private void handleLogout(
            HttpServletRequest request,
            HttpServletResponse response) throws IOException {
        BrainIdOAuthSession session = session(request);
        String idToken = session == null ? null : session.idToken();
        if (session != null && configuration.revokeOnLogout()) {
            revokeOnLogout(session);
        }
        HttpSession httpSession = request.getSession(false);
        if (httpSession != null) {
            httpSession.invalidate();
        }
        noStore(response);
        try {
            URI endSession = configuration.oidc().endSessionUrl(
                    idToken, configuration.postLogoutRedirectUri(), null);
            response.sendRedirect(endSession.toString());
        } catch (BrainIdOidcException exception) {
            if (configuration.postLogoutRedirectUri() != null) {
                response.sendRedirect(
                        configuration.postLogoutRedirectUri().toString());
            } else {
                response.setStatus(HttpServletResponse.SC_NO_CONTENT);
            }
        }
    }

    private void revokeOnLogout(BrainIdOAuthSession session) {
        try {
            String token = session.refreshToken() != null
                    ? session.refreshToken()
                    : session.accessToken();
            String tokenType = session.refreshToken() != null
                    ? "refresh_token"
                    : "access_token";
            configuration.oidc().revoke(token, tokenType);
        } catch (BrainIdOidcException exception) {
            LOGGER.log(
                    Level.WARNING,
                    "BrainID token revocation failed during logout",
                    exception);
        }
    }

    private BrainIdOAuthSession refresh(
            HttpServletRequest request,
            HttpServletResponse response,
            BrainIdOAuthSession session) throws IOException {
        if (session.refreshToken() == null || session.refreshToken().isBlank()) {
            clearSession(request);
            unauthenticated(request, response);
            return null;
        }
        try {
            OidcTokenSet tokens = configuration.oidc()
                    .refresh(session.refreshToken());
            BrainIdOAuthSession refreshed = session.withTokens(tokens);
            saveSession(request, refreshed);
            return refreshed;
        } catch (BrainIdOidcException exception) {
            if (exception.isInvalidGrant() || exception.isUnauthorized()) {
                clearSession(request);
                unauthenticated(request, response);
            } else {
                response.sendError(
                        HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                        "BrainID is unavailable");
            }
            return null;
        }
    }

    private void unauthenticated(
            HttpServletRequest request,
            HttpServletResponse response) throws IOException {
        if (!configuration.redirectOnUnauthenticated() || expectsJson(request)) {
            response.sendError(
                    HttpServletResponse.SC_UNAUTHORIZED,
                    "Authentication required");
            return;
        }
        String target = redirectPath(request, configuration.loginPath())
                + "?" + configuration.returnUrlParameter()
                + "=" + urlEncode(currentUrl(request));
        response.sendRedirect(target);
    }

    private String returnUrl(HttpServletRequest request) {
        return safeReturnUrl(
                request.getParameter(configuration.returnUrlParameter()),
                configuration.defaultReturnPath());
    }

    private static String currentUrl(HttpServletRequest request) {
        String query = request.getQueryString();
        return query == null || query.isBlank()
                ? request.getRequestURI()
                : request.getRequestURI() + "?" + query;
    }

    private static String safeReturnUrl(String value, String defaultPath) {
        if (value == null
                || value.isBlank()
                || !value.startsWith("/")
                || value.startsWith("//")
                || value.contains("\\")) {
            return defaultPath;
        }
        return value;
    }

    private static boolean expectsJson(HttpServletRequest request) {
        if (!"GET".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String accept = request.getHeader("Accept");
        if (accept != null
                && accept.toLowerCase(Locale.ROOT).contains("application/json")) {
            return true;
        }
        if ("XMLHttpRequest".equalsIgnoreCase(
                request.getHeader("X-Requested-With"))) {
            return true;
        }
        String fetchMode = request.getHeader("Sec-Fetch-Mode");
        return "cors".equalsIgnoreCase(fetchMode)
                || "same-origin".equalsIgnoreCase(fetchMode);
    }

    private static int loginFailureStatus(BrainIdOidcException exception) {
        if (exception.isUnauthorized()
                || exception.isInvalidGrant()
                || exception.isInvalidClient()) {
            return HttpServletResponse.SC_UNAUTHORIZED;
        }
        return HttpServletResponse.SC_SERVICE_UNAVAILABLE;
    }

    private static boolean stateMatches(String expected, String actual) {
        if (expected == null || actual == null) {
            return false;
        }
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.US_ASCII),
                actual.getBytes(StandardCharsets.US_ASCII));
    }

    private boolean isExcluded(String path) {
        for (String pattern : configuration.excludedPaths()) {
            if (BrainIdPathPattern.matches(pattern, path)) {
                return true;
            }
        }
        return false;
    }

    private static String path(HttpServletRequest request) {
        String requestUri = request.getRequestURI();
        String contextPath = request.getContextPath();
        if (contextPath == null || contextPath.isEmpty()) {
            return requestUri;
        }
        return requestUri.substring(contextPath.length());
    }

    private static String urlEncode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static void noStore(HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        response.setHeader("Pragma", "no-cache");
    }

    private static String redirectPath(
            HttpServletRequest request, String path) {
        String contextPath = request.getContextPath();
        if (contextPath == null
                || contextPath.isEmpty()
                || path.equals(contextPath)
                || path.startsWith(contextPath + "/")) {
            return path;
        }
        return contextPath + (path.startsWith("/") ? path : "/" + path);
    }

    private BrainIdOAuthSession session(HttpServletRequest request) {
        HttpSession httpSession = request.getSession(false);
        if (httpSession == null) {
            return null;
        }
        Object value = httpSession.getAttribute(BrainIdOAuthContext.SESSION_ATTRIBUTE);
        return value instanceof BrainIdOAuthSession session ? session : null;
    }

    private void saveSession(
            HttpServletRequest request, BrainIdOAuthSession session) {
        request.getSession(true).setAttribute(
                BrainIdOAuthContext.SESSION_ATTRIBUTE, session);
    }

    private static void clearSession(HttpServletRequest request) {
        HttpSession httpSession = request.getSession(false);
        if (httpSession != null) {
            httpSession.removeAttribute(BrainIdOAuthContext.SESSION_ATTRIBUTE);
        }
    }

    private static LoginState loginState(HttpSession session) {
        if (session == null) {
            return null;
        }
        Object value = session.getAttribute(BrainIdOAuthContext.LOGIN_STATE_ATTRIBUTE);
        return value instanceof LoginState state ? state : null;
    }

    private static void clearLoginState(HttpSession session) {
        if (session != null) {
            session.removeAttribute(BrainIdOAuthContext.LOGIN_STATE_ATTRIBUTE);
        }
    }

    private static String firstNonBlank(String first, String second) {
        return first != null && !first.isBlank() ? first : second;
    }

    private record LoginState(
            String state,
            String nonce,
            String codeVerifier,
            String returnUrl) implements Serializable {

        private static final long serialVersionUID = 1L;
    }
}
