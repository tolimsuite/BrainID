package cn.tolim.brainid.mgpt.security;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthTokenService;
import cn.tolim.brainid.communal.authentication.core.session.SessionManager;
import cn.tolim.brainid.communal.authentication.core.web.AuthorizationUtils;
import cn.tolim.brainid.communal.core.http.AuthorizationHeaderUtils;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.security.pat.PersonalAccessTokenAuthenticationFilter;
import cn.tolim.brainid.mgpt.authorization.ConsoleScopeGuard;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.text.ParseException;
import java.util.Set;

@Component
@Order(Ordered.LOWEST_PRECEDENCE - 100)
public class ManagementAuthInterceptor extends OncePerRequestFilter {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(ManagementAuthInterceptor.class);

    private final AuthTokenService authTokenService;
    private final SessionManager sessionManager;
    private final ManagementProblemWriter problemWriter;
    private final ConsoleScopeGuard consoleScopeGuard;

    public ManagementAuthInterceptor(AuthTokenService authTokenService,
                                      SessionManager sessionManager,
                                      ManagementProblemWriter problemWriter,
                                      ConsoleScopeGuard consoleScopeGuard) {
        this.authTokenService = authTokenService;
        this.sessionManager = sessionManager;
        this.problemWriter = problemWriter;
        this.consoleScopeGuard = consoleScopeGuard;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain)
            throws java.io.IOException, jakarta.servlet.ServletException {
        ManagementAccess access = ManagementPathPolicy.accessFor(request);
        if (access == ManagementAccess.NONE) {
            filterChain.doFilter(request, response);
            return;
        }
        // A personal access token already established the identity, so the management bearer and session checks must not run.
        if (!PersonalAccessTokenAuthenticationFilter.isAuthenticated(request)) {
            HttpSession existingSession = request.getSession(false);
            if (existingSession != null) {
                existingSession.removeAttribute(WebConstants.AUTHENTICATION);
            }
            if (AuthorizationHeaderUtils.resolveBearer(request) == null) {
                reject(request, response, HttpStatus.UNAUTHORIZED, "UNAUTHORIZED");
                return;
            }
            try {
                AuthorizationUtils.authenticate(request, authTokenService, sessionManager);
            } catch (ParseException exception) {
                reject(request, response, HttpStatus.UNAUTHORIZED, "UNAUTHORIZED");
                return;
            }
        }
        SignPrincipal principal = AuthorizationUtils.getPrincipal();
        if (principal == null) {
            reject(request, response, HttpStatus.UNAUTHORIZED, "UNAUTHORIZED");
            return;
        }
        if (access == ManagementAccess.ADMIN && !isPermitted(request, principal)) {
            reject(request, response, HttpStatus.FORBIDDEN, "FORBIDDEN");
            return;
        }
        filterChain.doFilter(request, response);
    }

    private boolean isPermitted(HttpServletRequest request, SignPrincipal principal) {
        if (principal.isRoleAdministrators()) {
            return true;
        }
        String instId = principal.getInstId();
        String userId = principal.getUserId();
        if (consoleScopeGuard.isInstanceAdmin(instId, userId)) {
            return true;
        }
        Set<ManagementScope> scopes = ManagementPathPolicy.scopesFor(request);
        if (scopes.contains(ManagementScope.ORGANIZATION)
                && consoleScopeGuard.hasOrgScope(instId, userId)) {
            return true;
        }
        return scopes.contains(ManagementScope.PROJECT)
                && consoleScopeGuard.hasProjectScope(instId, userId);
    }

    private void reject(HttpServletRequest request, HttpServletResponse response,
                        HttpStatus status, String code) throws java.io.IOException {
        LOGGER.info("Management request rejected: method={}, path={}, status={}, code={}",
                request.getMethod(), request.getRequestURI(), status.value(), code);
        problemWriter.write(response, status, code, status.getReasonPhrase());
    }
}
