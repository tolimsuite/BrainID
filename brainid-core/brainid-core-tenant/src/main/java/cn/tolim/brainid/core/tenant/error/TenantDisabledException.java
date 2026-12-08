package cn.tolim.brainid.core.tenant.error;

import cn.tolim.brainid.communal.core.error.ForbiddenException;

public final class TenantDisabledException extends ForbiddenException {

    public TenantDisabledException() {
        super(TenantErrorCodes.TENANT_DISABLED, "tenant is disabled");
    }
}