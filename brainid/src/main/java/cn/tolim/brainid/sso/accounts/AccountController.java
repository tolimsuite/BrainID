package cn.tolim.brainid.sso.accounts;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthJwt;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthTokenService;
import cn.tolim.brainid.communal.authentication.core.session.Session;
import cn.tolim.brainid.communal.authentication.core.web.AuthorizationUtils;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.event.AuditActor;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.sso.interactive.SignService;
import cn.tolim.brainid.sso.interactive.SignViews;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping(ApiVersion.PREFIX + "/sign/login/accounts")
public class AccountController {

    private final AccountSelectionService accountSelectionService;
    private final DeviceIdentifier deviceIdentifier;
    private final SignService signService;
    private final AuthTokenService authTokenService;

    public AccountController(AccountSelectionService accountSelectionService,
                             DeviceIdentifier deviceIdentifier,
                             SignService signService,
                             AuthTokenService authTokenService) {
        this.accountSelectionService = accountSelectionService;
        this.deviceIdentifier = deviceIdentifier;
        this.signService = signService;
        this.authTokenService = authTokenService;
    }

    @Operation(summary = "查询本设备可切换的登录账号")
    @GetMapping
    public SignViews.Envelope<AccountViews.Accounts> accounts(HttpServletRequest request,
                                                              HttpServletResponse response) {
        String deviceId = deviceIdentifier.resolve(request, response);
        String activeSessionId = activeSessionId(request);
        List<AccountViews.Account> accounts = accountSelectionService.accounts(deviceId).stream()
                .map(account -> view(account, activeSessionId))
                .toList();
        return SignViews.Envelope.success(new AccountViews.Accounts(accounts));
    }

    @Operation(summary = "切换到指定登录账号")
    @PostMapping("/switch")
    public SignViews.Envelope<SignViews.Token> switchAccount(
            @Valid @RequestBody AccountViews.SwitchRequest body,
            HttpServletRequest request,
            HttpServletResponse response) {
        String deviceId = deviceIdentifier.resolve(request, response);
        Session session = accountSelectionService.switchTo(
                deviceId, body.sessionId(), actor(request));
        HttpSession httpSession = request.getSession(true);
        httpSession.setAttribute(WebConstants.AUTHENTICATION, session.getAuthentication());
        request.changeSessionId();
        AuthJwt token = authTokenService.genAuthJwt(session.getAuthentication());
        UserInfo user = AuthorizationUtils.getUserInfo(session.getAuthentication());
        return SignViews.Envelope.success(
                signService.viewToken(token, user == null ? null : user.getOrgId()));
    }

    @Operation(summary = "移除设备上的指定登录账号")
    @PostMapping("/remove")
    public SignViews.Envelope<Void> remove(@Valid @RequestBody AccountViews.RemoveRequest body,
                                           HttpServletRequest request,
                                           HttpServletResponse response) {
        String deviceId = deviceIdentifier.resolve(request, response);
        boolean removingActive = body.sessionId().equals(activeSessionId(request));
        accountSelectionService.remove(deviceId, body.sessionId(), actor(request));
        if (removingActive) {
            HttpSession httpSession = request.getSession(false);
            if (httpSession != null) {
                httpSession.invalidate();
            }
        }
        return SignViews.Envelope.success();
    }

    private AccountViews.Account view(DeviceAccount account, String activeSessionId) {
        return new AccountViews.Account(
                account.sessionId(),
                account.userId(),
                account.username(),
                account.displayName(),
                account.instId(),
                account.sessionId().equals(activeSessionId),
                account.loginEpochMillis());
    }

    private String activeSessionId(HttpServletRequest request) {
        SignPrincipal principal = AuthorizationUtils.getPrincipal(authentication(request));
        return principal == null ? null : principal.getSessionId();
    }

    private AuditActor actor(HttpServletRequest request) {
        SignPrincipal principal = AuthorizationUtils.getPrincipal(authentication(request));
        if (principal == null) {
            return AuditActor.NONE;
        }
        return new AuditActor(principal.getUserId(), principal.getUsername(),
                principal.getInstId());
    }

    private Authentication authentication(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        return session == null
                ? null : (Authentication) session.getAttribute(WebConstants.AUTHENTICATION);
    }
}