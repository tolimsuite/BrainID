package cn.tolim.brainid.mgt.tenant.config;

import java.time.Clock;

import javax.sql.DataSource;

import cn.tolim.brainid.audit.service.AuditRecorder;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.core.tenant.repository.TenantRepository;
import cn.tolim.brainid.mgt.tenant.persistence.TenantDataSourceMapper;
import cn.tolim.brainid.mgt.tenant.service.TenantDataSourceRegistry;
import cn.tolim.brainid.mgt.tenant.service.TenantDataSourceService;
import cn.tolim.brainid.mgt.tenant.service.TenantDatabaseMigrator;
import cn.tolim.brainid.mgt.tenant.service.TenantRoutingDataSource;
import com.zaxxer.hikari.HikariDataSource;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.jdbc.autoconfigure.DataSourceProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.beans.factory.annotation.Qualifier;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(DataSourceProperties.class)
public class TenantDataSourceConfiguration {

    @Bean
    public DataSource defaultDataSource(DataSourceProperties properties) {
        HikariDataSource dataSource = properties.initializeDataSourceBuilder()
                .type(HikariDataSource.class)
                .build();
        dataSource.setPoolName("brainid-default");
        return dataSource;
    }

    @Bean
    public TenantDataSourceRegistry tenantDataSourceRegistry(
            @Qualifier("defaultDataSource") DataSource defaultDataSource, CryptoFacade crypto) {
        return new TenantDataSourceRegistry(defaultDataSource, crypto);
    }

    @Bean
    @Primary
    public DataSource dataSource(
            @Qualifier("defaultDataSource") DataSource defaultDataSource,
            TenantDataSourceRegistry registry) {
        return new TenantRoutingDataSource(defaultDataSource, registry);
    }

    @Bean
    public TenantDatabaseMigrator tenantDatabaseMigrator() {
        return new TenantDatabaseMigrator();
    }

    @Bean
    public TenantDataSourceService tenantDataSourceService(
            TenantRepository tenants,
            TenantDataSourceMapper mapper,
            CryptoFacade crypto,
            TenantDataSourceRegistry registry,
            TenantDatabaseMigrator migrator,
            @Qualifier("dataSource") DataSource dataSource,
            Clock clock,
            AuditRecorder audit) {
        return new TenantDataSourceService(
                tenants, mapper, crypto, registry, migrator, dataSource, clock, audit);
    }
}