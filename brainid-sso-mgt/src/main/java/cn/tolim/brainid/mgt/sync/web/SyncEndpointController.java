package cn.tolim.brainid.mgt.sync.web;

import cn.tolim.brainid.core.security.access.SecurityAccess;
import cn.tolim.brainid.mgt.sync.service.SyncEndpointSettingsService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/sync")
public final class SyncEndpointController {

    private final SyncEndpointSettingsService settings;
    private final SecurityAccess access;

    public SyncEndpointController(SyncEndpointSettingsService settings, SecurityAccess access) {
        this.settings = settings;
        this.access = access;
    }

    @GetMapping("/inbound/settings")
    public SyncInboundSettingsView inbound() {
        access.requireLoginId();
        return settings.getInbound();
    }

    @PutMapping("/inbound/settings")
    public SyncInboundSettingsView updateInbound(
            @RequestBody SyncInboundSettingsUpdateRequest request) {
        access.requireLoginId();
        return settings.updateInbound(request);
    }

    @GetMapping("/outbound/settings")
    public SyncOutboundSettingsView outbound() {
        access.requireLoginId();
        return settings.getOutbound();
    }

    @PutMapping("/outbound/settings")
    public SyncOutboundSettingsView updateOutbound(
            @RequestBody SyncOutboundSettingsUpdateRequest request) {
        access.requireLoginId();
        return settings.updateOutbound(request);
    }
}