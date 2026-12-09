package cn.tolim.brainid.mgt.sync.config;

import cn.tolim.brainid.audit.service.AuditRecorder;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.mgt.sync.persistence.SyncEndpointSettingsMapper;
import cn.tolim.brainid.mgt.sync.service.SyncEndpointSettingsService;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FullyQualifiedAnnotationBeanNameGenerator;

@Configuration(proxyBeanMethods = false)
@MapperScan(basePackageClasses = SyncEndpointSettingsMapper.class,
        nameGenerator = FullyQualifiedAnnotationBeanNameGenerator.class)
public class SyncEndpointConfiguration {

    @Bean
    public SyncEndpointSettingsService syncEndpointSettingsService(
            SyncEndpointSettingsMapper mapper, CryptoFacade crypto, AuditRecorder audit) {
        return new SyncEndpointSettingsService(mapper, crypto, audit);
    }
}