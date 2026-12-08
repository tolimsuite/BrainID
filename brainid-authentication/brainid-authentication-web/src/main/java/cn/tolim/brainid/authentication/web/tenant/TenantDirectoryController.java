package cn.tolim.brainid.authentication.web.tenant;

import java.util.Map;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.core.tenant.domain.Tenant;
import cn.tolim.brainid.core.tenant.domain.TenantCode;
import cn.tolim.brainid.core.tenant.domain.TenantProfile;
import cn.tolim.brainid.core.tenant.domain.TenantStatus;
import cn.tolim.brainid.core.tenant.error.TenantErrorCodes;
import cn.tolim.brainid.core.tenant.repository.TenantRepository;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/tenants")
public final class TenantDirectoryController {

    private final TenantRepository tenants;

    public TenantDirectoryController(TenantRepository tenants) {
        this.tenants = tenants;
    }

    @GetMapping("/{code}")
    public ResponseEntity<TenantDirectoryResponse> tenant(@PathVariable("code") String code) {
        TenantCode tenantCode;
        try {
            tenantCode = TenantCode.of(code);
        } catch (IllegalArgumentException e) {
            throw notFound();
        }
        Tenant tenant = this.tenants.findByCode(tenantCode).orElseThrow(TenantDirectoryController::notFound);
        if (tenant.status() != TenantStatus.ACTIVE) {
            throw new ConflictException(TenantErrorCodes.TENANT_DISABLED, "tenant is disabled");
        }
        Map<String, Object> branding = this.tenants.findProfile(tenant.id())
                .map(TenantProfile::branding)
                .orElseGet(Map::of);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(new TenantDirectoryResponse(tenant.code().value(), tenant.name(), branding));
    }

    private static NotFoundException notFound() {
        return new NotFoundException(TenantErrorCodes.TENANT_NOT_FOUND, "tenant not found");
    }
}