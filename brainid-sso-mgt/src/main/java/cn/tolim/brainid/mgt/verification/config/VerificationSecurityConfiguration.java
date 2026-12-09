package cn.tolim.brainid.mgt.verification.config;

import cn.tolim.brainid.audit.service.AuditRecorder;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.mgt.verification.persistence.VerificationChannelSelectionMapper;
import cn.tolim.brainid.mgt.verification.persistence.VerificationProviderConfigMapper;
import cn.tolim.brainid.mgt.verification.persistence.VerificationSecuritySettingsMapper;
import cn.tolim.brainid.mgt.verification.service.VerificationChannelSettingsService;
import cn.tolim.brainid.mgt.verification.service.VerificationSecuritySettingsService;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FullyQualifiedAnnotationBeanNameGenerator;

@Configuration(proxyBeanMethods = false)
@MapperScan(basePackageClasses = {VerificationSecuritySettingsMapper.class,
        VerificationChannelSelectionMapper.class, VerificationProviderConfigMapper.class},
        nameGenerator = FullyQualifiedAnnotationBeanNameGenerator.class)
public class VerificationSecurityConfiguration {

    @Bean
    public VerificationSecuritySettingsService verificationSecuritySettingsService(
            VerificationSecuritySettingsMapper mapper, AuditRecorder audit) {
        return new VerificationSecuritySettingsService(mapper, audit);
    }

    @Bean
    public VerificationChannelSettingsService verificationChannelSettingsService(
            VerificationChannelSelectionMapper selections,
            VerificationProviderConfigMapper configs,
            CryptoFacade crypto,
            AuditRecorder audit) {
        return new VerificationChannelSettingsService(selections, configs, crypto, audit);
    }
}