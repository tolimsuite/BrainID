package cn.tolim.brainid.sso.oauth;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthTokenService;
import cn.tolim.brainid.communal.authentication.core.session.SessionManager;
import cn.tolim.brainid.communal.authentication.core.web.AuthorizationUtils;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.sso.interactive.SignService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.text.ParseException;

@Tag(name = "OpenID Connect 登出")
@RestController
public class OidcLogoutController {

    private final OidcLogoutService logoutService;

    private final SessionManager sessionManager;

    private final AuthTokenService authTokenService;

    private final SignService signService;

    public OidcLogoutController(OidcLogoutService logoutService,
                                SessionManager sessionManager,
                                AuthTokenService authTokenService,
                                SignService signService) {
        this.logoutService = logoutService;
        this.sessionManager = sessionManager;
        this.authTokenService = authTokenService;
        this.signService = signService;
    }

    @Operation(summary = "OpenID Connect 会话登出", operationId = "oidcEndSession")
    @GetMapping(ApiVersion.PREFIX + "/connect/logout")
    public ResponseEntity<Void> logout(
            @RequestParam(name = "id_token_hint", required = false) String idTokenHint,
            @RequestParam(name = "post_logout_redirect_uri", required = false)
            String postLogoutRedirectUri,
            @RequestParam(name = "state", required = false) String state,
            HttpServletRequest request) throws ParseException {
        // The redirect target is resolved before the session is touched so an invalid request changes nothing.
        String target = logoutService.redirectTarget(idTokenHint, postLogoutRedirectUri, state);
        UserInfo user = endSession(request);
        signService.clearRememberMe(user);
        HttpHeaders headers = new HttpHeaders();
        headers.setLocation(URI.create(target));
        headers.add(HttpHeaders.SET_COOKIE,
                expiredCookie(request, AuthorizationUtils.BEARERTYPE.CONGRESS));
        return new ResponseEntity<>(headers, HttpStatus.FOUND);
    }

    private UserInfo endSession(HttpServletRequest request) throws ParseException {
        AuthorizationUtils.authenticate(request, authTokenService, sessionManager);
        HttpSession session = request.getSession(false);
        Authentication authentication = session == null
                ? null
                : (Authentication) session.getAttribute(WebConstants.AUTHENTICATION);
        SignPrincipal principal = AuthorizationUtils.getPrincipal(authentication);
        UserInfo user = AuthorizationUtils.getUserInfo(authentication);
        if (principal != null && user != null
                && principal.getSessionId() != null && !principal.getSessionId().isBlank()) {
            sessionManager.terminate(principal.getSessionId(), user.getId(), user.getUsername());
        }
        if (session != null) {
            session.invalidate();
        }
        return user;
    }

    private static String expiredCookie(HttpServletRequest request, String name) {
        return ResponseCookie.from(name, "")
                .httpOnly(true)
                .secure(request.isSecure())
                .sameSite("Lax")
                .path("/")
                .maxAge(0)
                .build()
                .toString();
    }
}