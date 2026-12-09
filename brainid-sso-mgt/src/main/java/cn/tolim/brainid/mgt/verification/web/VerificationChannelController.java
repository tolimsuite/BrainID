package cn.tolim.brainid.mgt.verification.web;

import cn.tolim.brainid.core.security.access.SecurityAccess;
import cn.tolim.brainid.mgt.verification.service.VerificationChannelSettingsService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/verification/channels")
public final class VerificationChannelController {

    private final VerificationChannelSettingsService settings;
    private final SecurityAccess access;

    public VerificationChannelController(
            VerificationChannelSettingsService settings, SecurityAccess access) {
        this.settings = settings;
        this.access = access;
    }

    @GetMapping("/{channel}")
    public ChannelSettingsView get(@PathVariable("channel") String channel) {
        access.requireLoginId();
        return settings.get(channel);
    }

    @PutMapping("/{channel}/selection")
    public ChannelSettingsView select(
            @PathVariable("channel") String channel,
            @RequestBody VerificationChannelSelectionRequest request) {
        access.requireLoginId();
        return settings.select(channel, request.provider());
    }

    @PutMapping("/{channel}/providers/{provider}")
    public ProviderSettingsView updateProvider(
            @PathVariable("channel") String channel,
            @PathVariable("provider") String provider,
            @RequestBody VerificationProviderUpdateRequest request) {
        access.requireLoginId();
        return settings.updateProvider(channel, provider, request);
    }

    @PostMapping("/{channel}/providers/{provider}/test")
    public VerificationProviderTestResult test(
            @PathVariable("channel") String channel,
            @PathVariable("provider") String provider) {
        access.requireLoginId();
        return settings.test(channel, provider);
    }
}