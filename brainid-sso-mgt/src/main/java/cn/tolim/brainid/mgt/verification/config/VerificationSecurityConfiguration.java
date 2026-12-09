package cn.tolim.brainid.mgt.verification.config;

import cn.tolim.brainid.audit.service.AuditRecorder;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.mgt.verification.persistence.VerificationChannelSelectionMapper;
import cn.tolim.brainid.mgt.verification.persistence.VerificationProviderConfigMapper;
import cn.tolim.brainid.mgt.verification.persistence.VerificationRecordMapper;
import cn.tolim.brainid.mgt.verification.persistence.VerificationSecuritySettingsMapper;
import cn.tolim.brainid.mgt.verification.persistence.VerificationTemplateMapper;
import cn.tolim.brainid.mgt.verification.service.VerificationChannelSettingsService;
import cn.tolim.brainid.mgt.verification.service.VerificationRecordService;
import cn.tolim.brainid.mgt.verification.service.VerificationSecuritySettingsService;
import cn.tolim.brainid.mgt.verification.service.VerificationTemplateService;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FullyQualifiedAnnotationBeanNameGenerator;

@Configuration(proxyBeanMethods = false)
@MapperScan(basePackageClasses = {VerificationSecuritySettingsMapper.class,
        VerificationChannelSelectionMapper.class, VerificationProviderConfigMapper.class,
        VerificationRecordMapper.class, VerificationTemplateMapper.class},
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

    @Bean
    public VerificationRecordService verificationRecordService(
            VerificationRecordMapper mapper, CryptoFacade crypto, AuditRecorder audit) {
        return new VerificationRecordService(mapper, crypto, audit);
    }

    @Bean
    public VerificationTemplateService verificationTemplateService(
            VerificationTemplateMapper mapper, AuditRecorder audit) {
        return new VerificationTemplateService(mapper, audit);
    }
}