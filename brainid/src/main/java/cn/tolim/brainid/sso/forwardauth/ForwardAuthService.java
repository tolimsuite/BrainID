package cn.tolim.brainid.sso.forwardauth;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthTokenService;
import cn.tolim.brainid.communal.authentication.core.session.SessionManager;
import cn.tolim.brainid.communal.authentication.core.web.AuthorizationUtils;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Component;

import java.text.ParseException;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

@Component
public class ForwardAuthService {

    private static final Logger _logger = LoggerFactory.getLogger(ForwardAuthService.class);

    private static final String FORWARDED_URI = "X-Forwarded-Uri";

    private static final String ORIGINAL_URL = "X-Original-URL";

    private static final Pattern NEWLINE = Pattern.compile("[\\r\\n]");

    private final AuthTokenService authTokenService;

    private final SessionManager sessionManager;

    public ForwardAuthService(AuthTokenService authTokenService, SessionManager sessionManager) {
        this.authTokenService = authTokenService;
        this.sessionManager = sessionManager;
    }

    public Optional<ForwardAuthIdentity> authenticate(HttpServletRequest request) throws ParseException {
        AuthorizationUtils.authenticate(request, authTokenService, sessionManager);
        SignPrincipal principal = AuthorizationUtils.getPrincipal();
        if (principal == null || !principal.isAuthenticated()) {
            logDecision(request, false);
            return Optional.empty();
        }
        logDecision(request, true);
        UserInfo user = principal.getUserInfo();
        return Optional.of(new ForwardAuthIdentity(
                principal.getUsername(),
                principal.getUserId(),
                principal.getInstId(),
                user == null ? null : user.getEmail(),
                roles(principal)));
    }

    private static List<String> roles(SignPrincipal principal) {
        Collection<? extends GrantedAuthority> authorities = principal.getAuthorities();
        if (authorities == null) {
            return List.of();
        }
        return authorities.stream()
                .map(GrantedAuthority::getAuthority)
                .toList();
    }

    private void logDecision(HttpServletRequest request, boolean authenticated) {
        // Forwarded URI headers describe the original request and are logged for troubleshooting only.
        if (authenticated) {
            _logger.debug("Forward-auth allow {} {} forwardedUri={} originalUrl={}",
                    request.getMethod(),
                    request.getRequestURI(),
                    loggedUri(request.getHeader(FORWARDED_URI)),
                    loggedUri(request.getHeader(ORIGINAL_URL)));
        } else {
            _logger.info("Forward-auth deny {} {} forwardedUri={} originalUrl={}",
                    request.getMethod(),
                    request.getRequestURI(),
                    loggedUri(request.getHeader(FORWARDED_URI)),
                    loggedUri(request.getHeader(ORIGINAL_URL)));
        }
    }

    private static String loggedUri(String uri) {
        if (uri == null || uri.isBlank()) {
            return "-";
        }
        // Query strings can carry credentials, so only the path portion reaches the log.
        String path = uri;
        int queryStart = path.indexOf('?');
        if (queryStart >= 0) {
            path = path.substring(0, queryStart);
        }
        return NEWLINE.matcher(path).replaceAll("");
    }
}