package cn.tolim.brainid.mgt.system.config;

import cn.tolim.brainid.audit.service.AuditRecorder;
import cn.tolim.brainid.mgt.system.persistence.SystemParameterGroupMapper;
import cn.tolim.brainid.mgt.system.service.SystemParameterService;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FullyQualifiedAnnotationBeanNameGenerator;

@Configuration(proxyBeanMethods = false)
@MapperScan(basePackageClasses = SystemParameterGroupMapper.class,
        nameGenerator = FullyQualifiedAnnotationBeanNameGenerator.class)
public class SystemParameterConfiguration {

    @Bean
    public SystemParameterService systemParameterService(
            SystemParameterGroupMapper mapper, AuditRecorder audit) {
        return new SystemParameterService(mapper, audit);
    }
}