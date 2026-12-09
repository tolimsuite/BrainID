package cn.tolim.brainid.mgt.system.web;

import cn.tolim.brainid.core.security.access.SecurityAccess;
import cn.tolim.brainid.mgt.system.service.SystemParameterService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/system")
public final class SystemParameterController {

    private final SystemParameterService parameters;
    private final SecurityAccess access;

    public SystemParameterController(SystemParameterService parameters, SecurityAccess access) {
        this.parameters = parameters;
        this.access = access;
    }

    @GetMapping("/parameters/global")
    public GlobalParametersView global() {
        access.requireLoginId();
        return parameters.getGlobal();
    }

    @PutMapping("/parameters/global")
    public GlobalParametersView updateGlobal(@RequestBody GlobalParametersUpdateRequest request) {
        access.requireLoginId();
        return parameters.updateGlobal(request);
    }

    @GetMapping("/parameters/session")
    public SessionParametersView session() {
        access.requireLoginId();
        return parameters.getSession();
    }

    @PutMapping("/parameters/session")
    public SessionParametersView updateSession(@RequestBody SessionParametersUpdateRequest request) {
        access.requireLoginId();
        return parameters.updateSession(request);
    }

    @GetMapping("/parameters/password")
    public PasswordParametersView password() {
        access.requireLoginId();
        return parameters.getPassword();
    }

    @PutMapping("/parameters/password")
    public PasswordParametersView updatePassword(@RequestBody PasswordParametersUpdateRequest request) {
        access.requireLoginId();
        return parameters.updatePassword(request);
    }

    @GetMapping("/captcha")
    public CaptchaSettingsView captcha() {
        access.requireLoginId();
        return parameters.getCaptcha();
    }

    @PutMapping("/captcha")
    public CaptchaSettingsView updateCaptcha(@RequestBody CaptchaSettingsUpdateRequest request) {
        access.requireLoginId();
        return parameters.updateCaptcha(request);
    }
}