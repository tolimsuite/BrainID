package cn.tolim.brainid.mgpt.login;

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

    @GetMapping("/get")
    public ApiEnvelope<LoginViews.LoginOptions> get() {
        return loginApplicationService.options();
    }

    @PostMapping("/signin")
    public ApiEnvelope<LoginViews.AuthToken> signIn(
            @Valid @RequestBody LoginViews.LoginRequest request) {
        return loginApplicationService.signIn(request);
    }

    @PostMapping("/mfa")
    public ApiEnvelope<LoginViews.AuthToken> mfa(
            @Valid @RequestBody LoginViews.LoginRequest request) {
        return loginApplicationService.mfa(request);
    }

    @PostMapping("/congress")
    public ApiEnvelope<LoginViews.AuthToken> congress(
            @Valid @RequestBody LoginViews.CongressRequest request,
            @RequestParam(name = "audience", defaultValue = "MANAGEMENT")
            CongressAudience audience) {
        return loginApplicationService.congress(request.congress(), audience);
    }
}
