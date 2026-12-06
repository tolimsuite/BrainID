package cn.tolim.brainid.mgpt.login;

import io.swagger.v3.oas.annotations.Operation;

import cn.tolim.brainid.communal.authentication.core.jwt.CongressAudience;
import cn.tolim.brainid.mgpt.support.ApiEnvelope;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/login")
public class LoginController {

    private final LoginApplicationService loginApplicationService;

    public LoginController(LoginApplicationService loginApplicationService) {
        this.loginApplicationService = loginApplicationService;
    }

    @Operation(summary = "读取管理台登录选项")
    @GetMapping("/get")
    public ApiEnvelope<LoginViews.LoginOptions> get() {
        return loginApplicationService.options();
    }

    @Operation(summary = "管理台账号密码登录")
    @PostMapping("/signin")
    public ApiEnvelope<LoginViews.AuthToken> signIn(
            @Valid @RequestBody LoginViews.LoginRequest request) {
        return loginApplicationService.signIn(request);
    }

    @Operation(summary = "完成管理台二次验证")
    @PostMapping("/mfa")
    public ApiEnvelope<LoginViews.AuthToken> mfa(
            @Valid @RequestBody LoginViews.LoginRequest request) {
        return loginApplicationService.mfa(request);
    }

    @Operation(summary = "创建管理台登录票据")
    @PostMapping("/congress")
    public ApiEnvelope<LoginViews.AuthToken> congress(
            @Valid @RequestBody LoginViews.CongressRequest request,
            @RequestParam(name = "audience", defaultValue = "MANAGEMENT")
            CongressAudience audience) {
        return loginApplicationService.congress(request.congress(), audience);
    }
}
