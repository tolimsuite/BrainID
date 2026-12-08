package cn.tolim.brainid.authentication.core.verification;

import cn.tolim.brainid.authentication.core.domain.AuthenticationResult;
import cn.tolim.brainid.authentication.core.domain.CodeChannel;
import cn.tolim.brainid.authentication.core.service.VerificationCodeFlow;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.core.tenant.context.CurrentTenant;
import cn.tolim.brainid.core.tenant.domain.Tenant;
import cn.tolim.brainid.core.tenant.domain.TenantCode;
import cn.tolim.brainid.core.tenant.domain.TenantStatus;
import cn.tolim.brainid.core.tenant.repository.TenantRepository;
import cn.tolim.brainid.core.tenant.error.TenantDisabledException;
import cn.tolim.brainid.core.tenant.error.TenantErrorCodes;

public final class TenantVerificationService {

    private final TenantRepository tenants;
    private final VerificationCodeFlow verificationCodeFlow;

    public TenantVerificationService(TenantRepository tenants, VerificationCodeFlow verificationCodeFlow) {
        this.tenants = tenants;
        this.verificationCodeFlow = verificationCodeFlow;
    }

    public void requestCode(CodeChannel channel, String subject) {
        requireActiveTenant();
        verificationCodeFlow.requestCode(channel, subject);
    }

    public AuthenticationResult authenticateCode(CodeChannel channel, String subject, String code) {
        requireActiveTenant();
        return verificationCodeFlow.authenticateCode(channel, subject, code);
    }

    public Tenant requireActiveTenant() {
        TenantCode code = CurrentTenant.require();
        Tenant tenant = tenants.findByCode(code)
                .orElseThrow(() -> new NotFoundException(
                        TenantErrorCodes.TENANT_NOT_FOUND, "tenant not found: " + code.value()));
        if (tenant.status() != TenantStatus.ACTIVE) {
            throw new TenantDisabledException();
        }
        return tenant;
    }
}