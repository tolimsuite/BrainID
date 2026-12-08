package cn.tolim.brainid.mgt.tenant.web;

import cn.tolim.brainid.core.security.access.SecurityAccess;
import cn.tolim.brainid.mgt.tenant.service.TenantDataSourceService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/tenants/{tenantId}/data-source")
public final class TenantDataSourceController {

    private final TenantDataSourceService dataSources;
    private final SecurityAccess access;

    public TenantDataSourceController(TenantDataSourceService dataSources, SecurityAccess access) {
        this.dataSources = dataSources;
        this.access = access;
    }

    @GetMapping
    public TenantDataSourceView get(@PathVariable("tenantId") long tenantId) {
        access.requireLoginId();
        return dataSources.get(tenantId);
    }

    @PutMapping
    public TenantDataSourceView upsert(
            @PathVariable("tenantId") long tenantId,
            @Valid @RequestBody TenantDataSourceUpsertRequest request) {
        access.requireLoginId();
        return dataSources.upsert(tenantId, request);
    }

    @PostMapping("/test")
    public TenantDataSourceTestResult test(@PathVariable("tenantId") long tenantId) {
        access.requireLoginId();
        return dataSources.test(tenantId);
    }

    @PostMapping("/migrate")
    public TenantDataSourceView migrate(@PathVariable("tenantId") long tenantId) {
        access.requireLoginId();
        return dataSources.migrate(tenantId);
    }

    @PutMapping("/enabled")
    public TenantDataSourceView setEnabled(
            @PathVariable("tenantId") long tenantId,
            @RequestBody TenantDataSourceEnabledRequest request) {
        access.requireLoginId();
        return dataSources.setEnabled(tenantId, request.enabled());
    }

    @GetMapping("/routing-check")
    public TenantDataSourceRoutingResult routingCheck(@PathVariable("tenantId") long tenantId) {
        access.requireLoginId();
        return dataSources.routingCheck(tenantId);
    }
}