package cn.tolim.brainid.mgt.integration.web;

import cn.tolim.brainid.core.security.access.SecurityAccess;
import cn.tolim.brainid.mgt.integration.service.PlatformLoginSettingsService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/integrations/login-settings")
public final class PlatformLoginSettingsController {

    private final PlatformLoginSettingsService settings;
    private final SecurityAccess access;

    public PlatformLoginSettingsController(
            PlatformLoginSettingsService settings, SecurityAccess access) {
        this.settings = settings;
        this.access = access;
    }

    @GetMapping
    public PlatformLoginSettingsView get() {
        access.requireLoginId();
        return settings.get();
    }

    @PutMapping
    public PlatformLoginSettingsView update(
            @RequestBody PlatformLoginSettingsUpdateRequest request) {
        access.requireLoginId();
        return settings.update(request);
    }
}