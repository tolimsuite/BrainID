package cn.tolim.brainid.sso.passwordless;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthTokenService;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.core.config.ApplicationConfig;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.sso.interactive.SignViews;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;


@Tag(name = "无密码登录")
@RestController
@RequestMapping(ApiVersion.PREFIX + "/sign/passwordless")
public class PasswordlessController {

    private final MagicLinkService magicLinkService;
    private final EmailOtpService emailOtpService;
    private final AuthTokenService authTokenService;
    private final ApplicationConfig applicationConfig;
    private final String ucUri;

    public PasswordlessController(MagicLinkService magicLinkService,
                                  EmailOtpService emailOtpService,
                                  AuthTokenService authTokenService,
                                  ApplicationConfig applicationConfig,
                                  @Value("${brainid.server.uc.uri:}") String ucUri) {
        this.magicLinkService = magicLinkService;
        this.emailOtpService = emailOtpService;
        this.authTokenService = authTokenService;
        this.applicationConfig = applicationConfig;
        this.ucUri = ucUri;
    }

    @Operation(summary = "发送一次性登录链接", operationId = "passwordlessMagicLinkSend")
    @PostMapping("/magic-link")
    public SignViews.Envelope<Void> sendMagicLink(
            @Valid @RequestBody PasswordlessViews.AccountRequest request,
            HttpServletRequest httpRequest) {
        magicLinkService.request(request.account(),
                WebContext.getRequestIpAddress(httpRequest),
                WebContext.getContextPath(httpRequest, false));
        return new SignViews.Envelope<>(0, MagicLinkService.ACCEPTED_MESSAGE, null);
    }

    @Operation(summary = "消费一次性登录链接", operationId = "passwordlessMagicLinkConsume")
    @GetMapping("/magic-link/consume")
    public void consumeMagicLinkGet(@RequestParam("token") String token,
                                    @RequestParam(name = "redirect", required = false)
                                    String redirect,
                                    HttpServletRequest request,
                                    HttpServletResponse response) throws IOException {
        consumeMagicLink(token, redirect, request, response);
    }

    @Operation(summary = "消费一次性登录链接", operationId = "passwordlessMagicLinkConsumePost")
    @PostMapping("/magic-link/consume")
    public void consumeMagicLinkPost(@RequestParam("token") String token,
                                     @RequestParam(name = "redirect", required = false)
                                     String redirect,
                                     HttpServletRequest request,
                                     HttpServletResponse response) throws IOException {
        consumeMagicLink(token, redirect, request, response);
    }

    @Operation(summary = "发送邮箱验证码", operationId = "passwordlessEmailOtpSend")
    @PostMapping("/email-otp/send")
    public SignViews.Envelope<Void> sendEmailOtp(
            @Valid @RequestBody PasswordlessViews.AccountRequest request,
            HttpServletRequest httpRequest) {
        emailOtpService.send(request.account(), WebContext.getRequestIpAddress(httpRequest));
        return new SignViews.Envelope<>(0, EmailOtpService.ACCEPTED_MESSAGE, null);
    }

    @Operation(summary = "校验邮箱验证码", operationId = "passwordlessEmailOtpVerify")
    @PostMapping("/email-otp/verify")
    public SignViews.Envelope<SignViews.Token> verifyEmailOtp(
            @Valid @RequestBody PasswordlessViews.EmailOtpVerification request) {
        return SignViews.Envelope.success(
                emailOtpService.verify(request.account(), request.code()));
    }

    private void consumeMagicLink(String token, String redirect, HttpServletRequest request,
                                  HttpServletResponse response) throws IOException {
        Authentication authentication =
                magicLinkService.consume(token, WebContext.getRequestIpAddress(request));
        String target = resolveTarget(redirect, request);
        if (authentication.getPrincipal() instanceof SignPrincipal principal
                && principal.getTwoFactor() > 0) {
            String stepUp = applicationConfig.getFrontendUri() + "/login/mfa?stepUpToken="
                    + URLEncoder.encode(authTokenService.genAuthJwt(authentication).getToken(),
                    StandardCharsets.UTF_8)
                    + "&stepUpTwoFactor=" + principal.getTwoFactor()
                    + "&redirect=" + URLEncoder.encode(target, StandardCharsets.UTF_8);
            response.sendRedirect(stepUp);
            return;
        }
        response.sendRedirect(target);
    }

    private String resolveTarget(String redirect, HttpServletRequest request) {
        if (StringUtils.hasText(redirect)
                && redirect.startsWith("/")
                && !redirect.startsWith("//")
                && redirect.indexOf('\\') < 0) {
            return redirect;
        }
        return StringUtils.hasText(ucUri) ? ucUri : WebContext.getContextPath(request, false);
    }
}