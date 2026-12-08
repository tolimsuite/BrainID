package cn.tolim.brainid.core.tenant.datasource.routing;

import java.util.Optional;

import cn.tolim.brainid.communal.datasource.router.DataSourceRouter;
import cn.tolim.brainid.core.tenant.context.CurrentTenant;
import cn.tolim.brainid.core.tenant.domain.TenantCode;

public final class TenantDataSourceRouter implements DataSourceRouter {

    @Override
    public Optional<String> currentRoute() {
        return CurrentTenant.code().map(TenantCode::value);
    }
}