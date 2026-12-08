package cn.tolim.brainid.mgt.tenant.web;

import java.util.List;

import cn.tolim.brainid.core.security.access.SecurityAccess;
import cn.tolim.brainid.mgt.tenant.service.TenantIntegrationService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/tenants/{tenantId}/integrations")
public final class TenantIntegrationController {

    private final TenantIntegrationService integrations;
    private final SecurityAccess access;

    public TenantIntegrationController(
            TenantIntegrationService integrations, SecurityAccess access) {
        this.integrations = integrations;
        this.access = access;
    }

    @GetMapping
    public List<TenantIntegrationView> list(@PathVariable("tenantId") long tenantId) {
        access.requireLoginId();
        return integrations.list(tenantId);
    }

    @PutMapping("/{provider}/{purpose}")
    public TenantIntegrationView upsert(
            @PathVariable("tenantId") long tenantId,
            @PathVariable("provider") String provider,
            @PathVariable("purpose") String purpose,
            @Valid @RequestBody TenantIntegrationUpsertRequest request) {
        access.requireLoginId();
        return integrations.upsert(tenantId, provider, purpose, request);
    }

    @PostMapping("/{provider}/{purpose}/test")
    public TenantIntegrationTestResult test(
            @PathVariable("tenantId") long tenantId,
            @PathVariable("provider") String provider,
            @PathVariable("purpose") String purpose) {
        access.requireLoginId();
        return integrations.test(tenantId, provider, purpose);
    }
}