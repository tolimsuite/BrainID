package cn.tolim.brainid.mgt.integration.records.config;

import cn.tolim.brainid.mgt.integration.records.persistence.IntegrationRecordsMapper;
import cn.tolim.brainid.mgt.integration.records.service.BindingRecordService;
import cn.tolim.brainid.mgt.integration.records.service.ExternalAuthorizationService;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FullyQualifiedAnnotationBeanNameGenerator;

@Configuration(proxyBeanMethods = false)
@MapperScan(basePackageClasses = IntegrationRecordsMapper.class,
        nameGenerator = FullyQualifiedAnnotationBeanNameGenerator.class)
public class IntegrationRecordsConfiguration {

    @Bean
    public BindingRecordService bindingRecordService(IntegrationRecordsMapper mapper) {
        return new BindingRecordService(mapper);
    }

    @Bean
    public ExternalAuthorizationService externalAuthorizationService(IntegrationRecordsMapper mapper) {
        return new ExternalAuthorizationService(mapper);
    }
}