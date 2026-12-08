package cn.tolim.brainid.mgt.tenant.config;

import java.time.Clock;

import cn.tolim.brainid.audit.service.AuditRecorder;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.core.identity.repository.LocalIdentityRepository;
import cn.tolim.brainid.core.tenant.repository.TenantMemberRepository;
import cn.tolim.brainid.core.tenant.repository.TenantRepository;
import cn.tolim.brainid.mgt.integration.persistence.PlatformLoginSettingsMapper;
import cn.tolim.brainid.mgt.integration.service.PlatformLoginSettingsService;
import cn.tolim.brainid.mgt.tenant.persistence.TenantAdminMapper;
import cn.tolim.brainid.mgt.tenant.persistence.TenantIntegrationMapper;
import cn.tolim.brainid.mgt.tenant.service.HttpTenantIntegrationTester;
import cn.tolim.brainid.mgt.tenant.service.TenantAdminService;
import cn.tolim.brainid.mgt.tenant.service.TenantIntegrationService;
import cn.tolim.brainid.mgt.tenant.service.TenantIntegrationTester;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FullyQualifiedAnnotationBeanNameGenerator;
import tools.jackson.databind.json.JsonMapper;

@Configuration(proxyBeanMethods = false)
@MapperScan(basePackageClasses = {TenantAdminMapper.class, PlatformLoginSettingsMapper.class},
        nameGenerator = FullyQualifiedAnnotationBeanNameGenerator.class)
public class TenantAdminConfiguration {

    @Bean
    public PlatformLoginSettingsService platformLoginSettingsService(
            PlatformLoginSettingsMapper mapper, AuditRecorder audit) {
        return new PlatformLoginSettingsService(mapper, audit);
    }

    @Bean
    public TenantIntegrationTester tenantIntegrationTester(JsonMapper jsonMapper) {
        return new HttpTenantIntegrationTester(jsonMapper);
    }

    @Bean
    public TenantIntegrationService tenantIntegrationService(
            TenantRepository tenants,
            TenantIntegrationMapper mapper,
            CryptoFacade crypto,
            TenantIntegrationTester tester,
            Clock clock,
            AuditRecorder audit) {
        return new TenantIntegrationService(tenants, mapper, crypto, tester, clock, audit);
    }

    @Bean
    public TenantAdminService tenantAdminService(
            TenantAdminMapper mapper,
            TenantRepository tenants,
            TenantMemberRepository members,
            LocalIdentityRepository accounts,
            AuditRecorder audit) {
        return new TenantAdminService(mapper, tenants, members, accounts, audit);
    }
}