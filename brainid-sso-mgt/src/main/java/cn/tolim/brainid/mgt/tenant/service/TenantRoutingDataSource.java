package cn.tolim.brainid.mgt.tenant.service;

import java.util.Map;
import java.util.Optional;

import javax.sql.DataSource;

import cn.tolim.brainid.core.tenant.context.CurrentTenant;
import cn.tolim.brainid.core.tenant.domain.TenantCode;
import org.springframework.jdbc.datasource.lookup.AbstractRoutingDataSource;

public final class TenantRoutingDataSource extends AbstractRoutingDataSource {

    private final DataSource defaultDataSource;
    private final TenantDataSourceRegistry registry;

    public TenantRoutingDataSource(DataSource defaultDataSource, TenantDataSourceRegistry registry) {
        this.defaultDataSource = defaultDataSource;
        this.registry = registry;
        setTargetDataSources(Map.of());
        setDefaultTargetDataSource(defaultDataSource);
        afterPropertiesSet();
    }

    @Override
    protected Object determineCurrentLookupKey() {
        return CurrentTenant.code().map(TenantCode::value).orElse(null);
    }

    @Override
    protected DataSource determineTargetDataSource() {
        Optional<String> tenantCode = CurrentTenant.code().map(TenantCode::value);
        if (tenantCode.isEmpty()) {
            return defaultDataSource;
        }
        Optional<DataSource> dataSource = registry.find(tenantCode.get());
        if (dataSource.isPresent()) {
            return dataSource.get();
        }
        if (registry.isConfigured(tenantCode.get())) {
            return UnavailableDataSource.INSTANCE;
        }
        return defaultDataSource;
    }
}