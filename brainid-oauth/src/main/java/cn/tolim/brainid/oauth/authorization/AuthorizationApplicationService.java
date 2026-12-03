package cn.tolim.brainid.oauth.authorization;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.session.SessionManager;
import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.account.service.LoginService;
import cn.tolim.brainid.communal.data.authz.decision.AuthorizationDecisionService;
import cn.tolim.brainid.communal.data.authz.decision.AuthorizationSnapshot;
import cn.tolim.brainid.communal.data.authz.decision.DecisionContext;
import cn.tolim.brainid.communal.data.authz.decision.DecisionResult;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.InvalidTokenException;
import cn.tolim.brainid.communal.protocol.oauth20.provider.OAuth2Authentication;
import cn.tolim.brainid.communal.protocol.oauth20.provider.token.ResourceServerTokenServices;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class AuthorizationApplicationService {

    static final int MAX_REQUESTS = 50;
    static final int MIN_LIMIT = 1;
    static final int MAX_LIMIT = 500;

    private final ResourceServerTokenServices tokenServices;
    private final LoginService loginService;
    private final SessionManager sessionManager;
    private final AuthorizationDecisionService decisionService;
    private final AuthorizationDecisionTelemetry decisionTelemetry;
    private final boolean checkSession;

    public AuthorizationApplicationService(
            @Qualifier("oauth20TokenServices") ResourceServerTokenServices tokenServices,
            LoginService loginService,
            SessionManager sessionManager,
            AuthorizationDecisionService decisionService,
            AuthorizationDecisionTelemetry decisionTelemetry,
            @Value("${brainid.authz.pdp.check-session:false}") boolean checkSession) {
        this.tokenServices = tokenServices;
        this.loginService = loginService;
        this.sessionManager = sessionManager;
        this.decisionService = decisionService;
        this.decisionTelemetry = decisionTelemetry;
        this.checkSession = checkSession;
    }

    public AuthorizationCheckResponse check(
            String authorization, AuthorizationCheckRequest request) {
        validateCheckRequest(request);
        DecisionContext context = decisionContext(authorization);
        long startedAt = System.nanoTime();
        DecisionResult result = decisionService.decide(context, request.toDomain());
        decisionTelemetry.record(
                context, result, Duration.ofNanos(System.nanoTime() - startedAt));
        return AuthorizationCheckResponse.from(result);
    }

    public AuthorizationSnapshotResponse snapshot(String authorization, int limit) {
        validateLimit(limit);
        DecisionContext context = decisionContext(authorization);
        AuthorizationSnapshot snapshot = decisionService.snapshot(context);
        boolean permissionsTruncated = snapshot.permissions().size() > limit;
        List<String> permissions = permissionsTruncated
                ? snapshot.permissions().subList(0, limit)
                : snapshot.permissions();
        AuthorizationSnapshot limited = new AuthorizationSnapshot(
                snapshot.appId(),
                snapshot.appName(),
                snapshot.accessMode(),
                permissions,
                snapshot.roles(),
                snapshot.groups(),
                snapshot.datasets(),
                snapshot.version(),
                snapshot.truncated() || permissionsTruncated);
        return AuthorizationSnapshotResponse.from(limited);
    }

    private DecisionContext decisionContext(String authorization) {
        OAuth2Authentication authentication = loadAuthentication(authorization);
        String appId = authentication.getOAuth2Request().getClientId();
        if (appId == null || appId.isBlank()) {
            throw new BadCredentialsException("Token has no client identity");
        }

        Authentication userAuthentication = authentication.getUserAuthentication();
        if (userAuthentication == null || userAuthentication.getPrincipal() == null) {
            throw new ValidationException(
                    "SUBJECT_REQUIRED", "Token must include a user subject");
        }
        if (!(userAuthentication.getPrincipal() instanceof SignPrincipal principal)) {
            throw new ValidationException(
                    "SUBJECT_REQUIRED", "Token subject must be a BrainID user");
        }

        String userId = principal.getUserId();
        String instId = principal.getInstId();
        if (userId == null || userId.isBlank() || instId == null || instId.isBlank()) {
            throw new BadCredentialsException(
                    "Token subject is missing required identity");
        }

        UserInfo user = loginService.findById(userId);
        if (user != null && !instId.equals(user.getInstId())) {
            throw new BadCredentialsException(
                    "Token subject tenant does not match the current user");
        }
        boolean subjectEnabled = user != null && user.getStatus() == ConstsStatus.ACTIVE;

        if (checkSession && sessionManager.get(principal.getSessionId()) == null) {
            throw new SessionTerminatedException("Token session is no longer active");
        }

        String username = user == null ? principal.getUsername() : user.getUsername();
        String displayName = user == null ? null : user.getDisplayName();
        String departmentId = user == null ? null : user.getDepartmentId();
        return new DecisionContext(
                appId,
                instId,
                userId,
                username,
                displayName,
                departmentId,
                principal.getSessionId(),
                principal.isRoleAdministrators(),
                subjectEnabled);
    }

    private OAuth2Authentication loadAuthentication(String authorization) {
        String token = resolveBearerToken(authorization);
        try {
            OAuth2Authentication authentication = tokenServices.loadAuthentication(token);
            if (authentication == null) {
                throw new BadCredentialsException("Invalid bearer token");
            }
            return authentication;
        } catch (InvalidTokenException exception) {
            throw new BadCredentialsException(
                    "Invalid or expired bearer token", exception);
        }
    }

    private String resolveBearerToken(String authorization) {
        if (authorization == null || authorization.isBlank()) {
            throw new BadCredentialsException("Bearer token is required");
        }
        int separator = authorization.indexOf(' ');
        if (separator != 6
                || !authorization.regionMatches(true, 0, "Bearer", 0, 6)) {
            throw new BadCredentialsException("Authorization header must contain a bearer token");
        }
        String token = authorization.substring(separator + 1).trim();
        if (token.isEmpty() || token.chars().anyMatch(Character::isWhitespace)) {
            throw new BadCredentialsException("Authorization header must contain a bearer token");
        }
        return token;
    }

    private void validateCheckRequest(AuthorizationCheckRequest request) {
        if (request == null) {
            throw invalidInput("request body is required");
        }
        List<AuthorizationItem> requests = request.requests();
        if (requests == null || requests.isEmpty()) {
            throw invalidInput("requests must contain between 1 and " + MAX_REQUESTS + " items");
        }
        if (requests.size() > MAX_REQUESTS) {
            throw invalidInput("requests must contain between 1 and " + MAX_REQUESTS + " items");
        }

        Set<String> codes = new HashSet<>();
        for (AuthorizationItem item : requests) {
            if (item == null || item.code() == null || item.code().isBlank()) {
                throw invalidInput("request items must contain a code");
            }
            if (!codes.add(item.code())) {
                throw invalidInput("duplicate request code: " + item.code());
            }
            if (item.data() != null && item.data().attributes() != null) {
                for (ResourceAttribute attribute : item.data().attributes()) {
                    if (attribute == null || attribute.value() == null) {
                        throw invalidInput("resource attributes must be complete");
                    }
                }
            }
        }
    }

    private void validateLimit(int limit) {
        if (limit < MIN_LIMIT || limit > MAX_LIMIT) {
            throw invalidInput(
                    "limit must be between " + MIN_LIMIT + " and " + MAX_LIMIT);
        }
    }

    private ValidationException invalidInput(String message) {
        return new ValidationException("AUTHORIZATION_INPUT_INVALID", message);
    }
}
