package cn.tolim.brainid.mgt.verification.web;

import cn.tolim.brainid.core.security.access.SecurityAccess;
import cn.tolim.brainid.mgt.verification.service.VerificationSecuritySettingsService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/verification/security-settings")
public final class VerificationSecurityController {

    private final VerificationSecuritySettingsService settings;
    private final SecurityAccess access;

    public VerificationSecurityController(
            VerificationSecuritySettingsService settings, SecurityAccess access) {
        this.settings = settings;
        this.access = access;
    }

    @GetMapping
    public VerificationSecuritySettingsView get() {
        access.requireLoginId();
        return settings.get();
    }

    @PutMapping
    public VerificationSecuritySettingsView update(
            @Valid @RequestBody VerificationSecuritySettingsUpdateRequest request) {
        access.requireLoginId();
        return settings.update(request);
    }
}