package cn.tolim.brainid.mgt.integration.config;

import java.time.Clock;

import cn.tolim.brainid.audit.service.AuditRecorder;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.mgt.integration.persistence.PlatformIntegrationMapper;
import cn.tolim.brainid.mgt.integration.persistence.PlatformLoginSettingsMapper;
import cn.tolim.brainid.mgt.integration.service.HttpPlatformIntegrationTester;
import cn.tolim.brainid.mgt.integration.service.PlatformIntegrationService;
import cn.tolim.brainid.mgt.integration.service.PlatformIntegrationTester;
import cn.tolim.brainid.mgt.integration.service.PlatformLoginSettingsService;
import cn.tolim.brainid.mgt.log.service.SyncLogService;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FullyQualifiedAnnotationBeanNameGenerator;
import tools.jackson.databind.json.JsonMapper;

@Configuration(proxyBeanMethods = false)
@MapperScan(basePackageClasses = {PlatformLoginSettingsMapper.class, PlatformIntegrationMapper.class},
        nameGenerator = FullyQualifiedAnnotationBeanNameGenerator.class)
public class IntegrationConfiguration {

    @Bean
    public PlatformLoginSettingsService platformLoginSettingsService(
            PlatformLoginSettingsMapper mapper, AuditRecorder audit) {
        return new PlatformLoginSettingsService(mapper, audit);
    }

    @Bean
    public PlatformIntegrationTester platformIntegrationTester(JsonMapper jsonMapper) {
        return new HttpPlatformIntegrationTester(jsonMapper);
    }

    @Bean
    public PlatformIntegrationService platformIntegrationService(
            PlatformIntegrationMapper mapper,
            CryptoFacade crypto,
            PlatformIntegrationTester tester,
            Clock clock,
            AuditRecorder audit,
            SyncLogService syncLogs) {
        return new PlatformIntegrationService(mapper, crypto, tester, clock, audit, syncLogs);
    }
}