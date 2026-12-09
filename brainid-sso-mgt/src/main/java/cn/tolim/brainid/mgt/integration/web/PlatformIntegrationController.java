package cn.tolim.brainid.mgt.integration.web;

import java.util.List;

import cn.tolim.brainid.core.security.access.SecurityAccess;
import cn.tolim.brainid.mgt.integration.service.PlatformIntegrationService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/integrations/platforms")
public final class PlatformIntegrationController {

    private final PlatformIntegrationService integrations;
    private final SecurityAccess access;

    public PlatformIntegrationController(
            PlatformIntegrationService integrations, SecurityAccess access) {
        this.integrations = integrations;
        this.access = access;
    }

    @GetMapping
    public List<PlatformIntegrationView> list() {
        access.requireLoginId();
        return integrations.list();
    }

    @PutMapping("/{provider}/{purpose}")
    public PlatformIntegrationView upsert(
            @PathVariable("provider") String provider,
            @PathVariable("purpose") String purpose,
            @Valid @RequestBody PlatformIntegrationUpsertRequest request) {
        access.requireLoginId();
        return integrations.upsert(provider, purpose, request);
    }

    @PostMapping("/{provider}/{purpose}/test")
    public PlatformIntegrationTestResult test(
            @PathVariable("provider") String provider,
            @PathVariable("purpose") String purpose) {
        access.requireLoginId();
        return integrations.test(provider, purpose);
    }
}