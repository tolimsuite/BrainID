package cn.tolim.brainid.core.tenant.datasource.support;

import java.util.LinkedHashMap;
import java.util.Map;

import javax.sql.DataSource;

import cn.tolim.brainid.communal.datasource.routing.RoutingDataSource;
import cn.tolim.brainid.core.tenant.domain.TenantCode;
import cn.tolim.brainid.core.tenant.datasource.routing.TenantDataSourceRouter;

public final class TenantDataSources {

    private TenantDataSources() {
    }

    public static RoutingDataSource create(DataSource defaultDataSource, Map<String, DataSource> tenantDataSources) {
        if (defaultDataSource == null) {
            throw new IllegalArgumentException("defaultDataSource must not be null");
        }
        if (tenantDataSources == null) {
            throw new IllegalArgumentException("tenantDataSources must not be null");
        }
        Map<String, DataSource> targets = new LinkedHashMap<>(tenantDataSources.size());
        tenantDataSources.forEach((tenant, dataSource) -> {
            if (tenant == null) {
                throw new IllegalArgumentException("tenantDataSources must not contain a null tenant code");
            }
            TenantCode code = TenantCode.of(tenant);
            if (dataSource == null) {
                throw new IllegalArgumentException(
                        "tenantDataSources must not contain a null data source for tenant '" + code.value() + "'");
            }
            if (targets.putIfAbsent(code.value(), dataSource) != null) {
                throw new IllegalArgumentException(
                        "tenantDataSources must not contain duplicate tenant code '" + code.value() + "'");
            }
        });
        return new RoutingDataSource(new TenantDataSourceRouter(), targets, defaultDataSource);
    }
}