package cn.tolim.brainid.core.tenant.context;

import java.util.Optional;

import cn.tolim.brainid.communal.context.request.RequestContext;
import cn.tolim.brainid.communal.context.scope.RequestContexts;
import cn.tolim.brainid.core.tenant.domain.TenantCode;
import cn.tolim.brainid.core.tenant.error.TenantRequiredException;

public final class CurrentTenant {

    public static Optional<TenantCode> code() {
        return RequestContexts.current()
                .map(RequestContext::tenantId)
                .map(TenantCode::of);
    }

    public static TenantCode require() {
        return code().orElseThrow(TenantRequiredException::new);
    }

    private CurrentTenant() {
    }
}