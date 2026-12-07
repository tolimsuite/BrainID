package cn.tolim.brainid.interactive;

import cn.tolim.brainid.communal.core.api.ApiVersion;
import io.swagger.v3.oas.annotations.Operation;
import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthJwt;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthRefreshTokenService;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthTokenService;
import cn.tolim.brainid.communal.authentication.core.jwt.CongressAudience;
import cn.tolim.brainid.communal.authentication.core.jwt.RefreshTokenReuseException;
import cn.tolim.brainid.communal.authentication.core.session.Session;
import cn.tolim.brainid.communal.authentication.core.session.SessionManager;
import cn.tolim.brainid.communal.authentication.core.web.AuthorizationUtils;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.text.ParseException;
@RestController
@RequestMapping(ApiVersion.PREFIX + "/sign")
public class SignController {

    private final SignService signService;
    private final SessionManager sessionManager;
    private final AuthTokenService authTokenService;
    private final AuthRefreshTokenService refreshTokenService;
    private final RefreshTokenCookie refreshTokenCookie;

    public SignController(SignService signService,
                          SessionManager sessionManager,
                          AuthTokenService authTokenService,
                          AuthRefreshTokenService refreshTokenService,
                          RefreshTokenCookie refreshTokenCookie) {
        this.signService = signService;
        this.sessionManager = sessionManager;
        this.authTokenService = authTokenService;
        this.refreshTokenService = refreshTokenService;
        this.refreshTokenCookie = refreshTokenCookie;
    }

    @Operation(summary = "读取当前会话令牌", operationId = "signCurrentSession")
    @GetMapping("/login/session")
    public SignViews.Envelope<SignViews.Token> currentSession(HttpServletRequest request) {
        HttpSession httpSession = request.getSession(false);
        Authentication authentication = httpSession == null
                ? null
                : (Authentication) httpSession.getAttribute(WebConstants.AUTHENTICATION);
        SignPrincipal principal = AuthorizationUtils.getPrincipal(authentication);
        if (principal == null || principal.getSessionId() == null
                || principal.getSessionId().isBlank()) {
            return SignViews.Envelope.success();
        }
        Session session = sessionManager.get(principal.getSessionId());
        if (session == null) {
            return SignViews.Envelope.success();
        }
        signService.registerAccount(authentication);
        AuthJwt token = authTokenService.genAuthJwt(session.getAuthentication());
        UserInfo user = AuthorizationUtils.getUserInfo(session.getAuthentication());
        return SignViews.Envelope.success(
                signService.viewToken(token, user == null ? null : user.getOrgId()));
    }

    @Operation(summary = "解析邮箱所属组织")
    @GetMapping("/org/resolve")
    public SignViews.OrgResolution resolveOrganization(
            @RequestParam("email") String email,
            @RequestParam(name = "instId", required = false) String instId) {
        return signService.resolveOrganization(email, instId);
    }

    @Operation(summary = "读取登录页选项")
    @GetMapping("/login/get")
    public SignViews.Envelope<SignViews.LoginOptions> options() {
        return signService.options();
    }

    @Operation(summary = "账号密码登录")
    @PostMapping("/login/signin")
    public SignViews.Envelope<SignViews.Token> signIn(
            @Valid @RequestBody SignViews.LoginRequest request) {
        return signService.signIn(request);
    }

    @Operation(summary = "完成二次认证登录")
    @PostMapping("/login/mfa")
    public SignViews.Envelope<SignViews.Token> mfa(
            @Valid @RequestBody SignViews.LoginRequest request) {
        return signService.completeTwoFactor(request);
    }

    @Operation(summary = "发送手机验证码")
    @PostMapping("/login/otp/mobile")
    public SignViews.Envelope<Void> sendMobileOtp(
            @Valid @RequestBody SignViews.OtpRequest request) {
        return signService.sendMobileOtp(request);
    }

    @Operation(summary = "发送密码重置验证码")
    @PostMapping("/login/password/send")
    public SignViews.Envelope<Void> sendPasswordResetCode(
            @Valid @RequestBody SignViews.PasswordResetRequest request) {
        return signService.sendPasswordResetCode(request);
    }

    @Operation(summary = "重置密码")
    @PostMapping("/login/password/reset")
    public SignViews.Envelope<Void> resetPassword(
            @Valid @RequestBody SignViews.PasswordResetConfirm request) {
        return signService.resetPassword(request);
    }

    @Operation(summary = "使用记住我凭证登录")
    @GetMapping("/login/remember")
    public SignViews.Envelope<SignViews.Token> rememberMe(HttpServletRequest request) {
        return signService.rememberMe(request);
    }

    @Operation(summary = "签发会话通证票据")
    @PostMapping("/login/congress")
    public SignViews.Envelope<String> congress(
            HttpServletRequest request,
            @RequestParam(name = "audience", defaultValue = "MANAGEMENT")
            CongressAudience audience) throws ParseException {
        AuthorizationUtils.authenticate(request, authTokenService, sessionManager);
        return signService.createCongress(AuthorizationUtils.getAuthentication(), audience);
    }

    @Operation(summary = "使用信任票据登录")
    @GetMapping("/login/trust")
    public SignViews.Envelope<SignViews.Token> trust(@RequestParam("ticket") String ticket) {
        return signService.trust(ticket);
    }

    @Operation(summary = "退出登录")
    @GetMapping("/logout")
    public SignViews.Envelope<Void> logout(HttpServletRequest request,
                                           HttpServletResponse response) throws ParseException {
        AuthorizationUtils.authenticate(request, authTokenService, sessionManager);
        HttpSession session = request.getSession(false);
        Authentication authentication = session == null
                ? null
                : (Authentication) session.getAttribute(WebConstants.AUTHENTICATION);
        SignPrincipal principal = AuthorizationUtils.getPrincipal(authentication);
        UserInfo currentUser = AuthorizationUtils.getUserInfo(authentication);
        if (principal != null
                && currentUser != null
                && principal.getSessionId() != null
                && !principal.getSessionId().isBlank()) {
            sessionManager.terminate(principal.getSessionId(),
                    currentUser.getId(), currentUser.getUsername());
        }
        signService.forgetAccount(request);
        if (session != null) {
            session.invalidate();
        }
        signService.clearRememberMe(currentUser);
        refreshTokenCookie.clear(response);
        return SignViews.Envelope.success();
    }

    @Operation(summary = "读取当前机构信息")
    @GetMapping("/inst/get")
    public SignViews.Envelope<SignViews.InstitutionSummary> institution() {
        return SignViews.Envelope.success(
                signService.options().data().inst());
    }

    @Operation(summary = "刷新访问令牌")
    @PostMapping("/auth/token/refresh")
    public SignViews.Envelope<SignViews.Token> refreshPost(
            @Valid @RequestBody(required = false) RefreshTokenRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) throws ParseException {
        String bodyToken = request == null ? null : request.refreshToken();
        return refresh(refreshTokenCookie.resolve(httpRequest, bodyToken), httpResponse);
    }

    private SignViews.Envelope<SignViews.Token> refresh(String refreshToken,
                                                        HttpServletResponse response)
            throws ParseException {
        if (!refreshTokenService.validateJwtToken(refreshToken)) {
            refreshTokenCookie.clear(response);
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Refresh token is invalid");
        }
        String sessionId = refreshTokenService.resolveSessionId(refreshToken);
        if (sessionId == null || sessionId.isBlank()) {
            refreshTokenCookie.clear(response);
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Refresh token is invalid");
        }
        Session session = sessionManager.refresh(sessionId);
        if (session == null) {
            refreshTokenCookie.clear(response);
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Session has expired");
        }
        String nextRefreshToken;
        try {
            nextRefreshToken = refreshTokenService.rotateRefreshToken(
                    refreshToken, session.getAuthentication());
        } catch (RefreshTokenReuseException e) {
            terminate(sessionId);
            refreshTokenCookie.clear(response);
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Refresh token reuse detected");
        }
        AuthJwt token = authTokenService.genAuthJwt(
                session.getAuthentication(), nextRefreshToken);
        UserInfo user = AuthorizationUtils.getUserInfo(session.getAuthentication());
        return SignViews.Envelope.success(
                signService.viewToken(token, user == null ? null : user.getOrgId()));
    }

    private void terminate(String sessionId) {
        Session session = sessionManager.get(sessionId);
        if (session != null
                && session.getAuthentication().getPrincipal() instanceof SignPrincipal principal) {
            UserInfo userInfo = principal.getUserInfo();
            sessionManager.terminate(
                    sessionId, userInfo.getId(), userInfo.getUsername());
        }
    }
}
