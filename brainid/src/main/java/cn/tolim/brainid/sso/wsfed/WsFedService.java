package cn.tolim.brainid.sso.wsfed;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.session.SessionManager;
import cn.tolim.brainid.communal.authentication.core.web.AuthorizationUtils;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.sso.interactive.SignService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.web.util.UriUtils;

import java.nio.charset.StandardCharsets;

@Service
public class WsFedService {

    static final String LOGIN_PAGE = ApiVersion.PREFIX + "/sign/login";

    static final String LOGGED_OUT_PAGE = ApiVersion.PREFIX + "/sign/login/get";

    private final WsFedRealmRegistry realmRegistry;

    private final WsFedTokenIssuer tokenIssuer;

    private final SessionManager sessionManager;

    private final SignService signService;

    public WsFedService(WsFedRealmRegistry realmRegistry,
                        WsFedTokenIssuer tokenIssuer,
                        SessionManager sessionManager,
                        SignService signService) {
        this.realmRegistry = realmRegistry;
        this.tokenIssuer = tokenIssuer;
        this.sessionManager = sessionManager;
        this.signService = signService;
    }

    public WsFedOutcome handle(WsFedRequest request, HttpServletRequest httpRequest) {
        realmRegistry.verifyRegistered(request.realm());
        return switch (request.action()) {
            case SIGN_IN -> signIn(request, httpRequest);
            case SIGN_OUT -> signOut(request, httpRequest);
        };
    }

    private WsFedOutcome signIn(WsFedRequest request, HttpServletRequest httpRequest) {
        UserInfo user = authenticatedUser(httpRequest);
        if (user == null) {
            return new WsFedOutcome.Redirect(LOGIN_PAGE + "?continue="
                    + UriUtils.encodeQueryParam(request.returnUrl(), StandardCharsets.UTF_8));
        }
        return new WsFedOutcome.FormPost(request.replyUrl(),
                tokenIssuer.issue(request, user), request.context());
    }

    private WsFedOutcome signOut(WsFedRequest request, HttpServletRequest httpRequest) {
        endSession(httpRequest);
        if (request.replyUrl() == null) {
            return new WsFedOutcome.Redirect(LOGGED_OUT_PAGE);
        }
        if (request.context() == null) {
            return new WsFedOutcome.Redirect(request.replyUrl());
        }
        String redirect = UriComponentsBuilder.fromUriString(request.replyUrl())
                .queryParam("wctx", UriUtils.encodeQueryParam(
                        request.context(), StandardCharsets.UTF_8))
                .build(true)
                .toUriString();
        return new WsFedOutcome.Redirect(redirect);
    }

    private UserInfo authenticatedUser(HttpServletRequest request) {
        SignPrincipal principal = AuthorizationUtils.getPrincipal(sessionAuthentication(request));
        if (principal == null || !principal.isAuthenticated()
                || principal.getSessionId() == null || principal.getSessionId().isBlank()) {
            return null;
        }
        UserInfo user = principal.getUserInfo();
        if (user == null || sessionManager.get(principal.getSessionId()) == null) {
            return null;
        }
        return user;
    }

    private void endSession(HttpServletRequest request) {
        HttpSession httpSession = request.getSession(false);
        Authentication authentication = httpSession == null ? null
                : (Authentication) httpSession.getAttribute(WebConstants.AUTHENTICATION);
        SignPrincipal principal = AuthorizationUtils.getPrincipal(authentication);
        UserInfo user = AuthorizationUtils.getUserInfo(authentication);
        if (principal != null && user != null
                && principal.getSessionId() != null && !principal.getSessionId().isBlank()) {
            sessionManager.terminate(principal.getSessionId(), user.getId(), user.getUsername());
        }
        if (httpSession != null) {
            httpSession.invalidate();
        }
        signService.clearRememberMe(user);
    }

    private static Authentication sessionAuthentication(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        return session == null
                ? null
                : (Authentication) session.getAttribute(WebConstants.AUTHENTICATION);
    }
}