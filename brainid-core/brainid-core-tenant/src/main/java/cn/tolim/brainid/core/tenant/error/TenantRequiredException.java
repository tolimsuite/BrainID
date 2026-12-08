package cn.tolim.brainid.core.tenant.error;

import cn.tolim.brainid.communal.core.error.ForbiddenException;

public class TenantRequiredException extends ForbiddenException {

    public TenantRequiredException() {
        super(TenantErrorCodes.TENANT_REQUIRED, "tenant is required");
    }
}