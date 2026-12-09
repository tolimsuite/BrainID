package cn.tolim.brainid.mgt.openplatform.config;

import java.time.Clock;

import cn.tolim.brainid.audit.service.AuditRecorder;
import cn.tolim.brainid.mgt.openplatform.persistence.AuthorizationAdminMapper;
import cn.tolim.brainid.mgt.openplatform.persistence.OpenAppSettingsMapper;
import cn.tolim.brainid.mgt.openplatform.service.AuthorizationRecordService;
import cn.tolim.brainid.mgt.openplatform.service.OpenAppSettingsService;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FullyQualifiedAnnotationBeanNameGenerator;

@Configuration(proxyBeanMethods = false)
@MapperScan(basePackageClasses = {OpenAppSettingsMapper.class, AuthorizationAdminMapper.class},
        nameGenerator = FullyQualifiedAnnotationBeanNameGenerator.class)
public class OpenPlatformConfiguration {

    @Bean
    public OpenAppSettingsService openAppSettingsService(
            OpenAppSettingsMapper mapper, AuditRecorder audit) {
        return new OpenAppSettingsService(mapper, audit);
    }

    @Bean
    public AuthorizationRecordService authorizationRecordService(
            AuthorizationAdminMapper mapper, AuditRecorder audit, Clock clock) {
        return new AuthorizationRecordService(mapper, audit, clock);
    }
}