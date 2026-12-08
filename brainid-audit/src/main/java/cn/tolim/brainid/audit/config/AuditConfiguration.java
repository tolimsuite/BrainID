package cn.tolim.brainid.audit.config;

import cn.tolim.brainid.audit.aspect.AuditLogAspect;
import cn.tolim.brainid.audit.persistence.AuditEventMapper;
import cn.tolim.brainid.audit.persistence.MybatisAuditEventRepository;
import cn.tolim.brainid.audit.repository.AuditEventRepository;
import cn.tolim.brainid.audit.service.AuditCsvExporter;
import cn.tolim.brainid.audit.service.AuditQueryService;
import cn.tolim.brainid.audit.service.AuditRecorder;
import cn.tolim.brainid.audit.service.AuditRetentionService;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@MapperScan(basePackageClasses = AuditEventMapper.class)
public class AuditConfiguration {

    @Bean
    public AuditEventRepository auditEventRepository(AuditEventMapper auditEvents) {
        return new MybatisAuditEventRepository(auditEvents);
    }

    @Bean
    public AuditRecorder auditRecorder(AuditEventRepository repository) {
        return new AuditRecorder(repository);
    }

    @Bean
    public AuditQueryService auditQueryService(AuditEventRepository repository) {
        return new AuditQueryService(repository);
    }

    @Bean
    public AuditCsvExporter auditCsvExporter() {
        return new AuditCsvExporter();
    }

    @Bean
    public AuditRetentionService auditRetentionService(AuditEventRepository repository) {
        return new AuditRetentionService(repository);
    }

    @Bean
    public AuditLogAspect auditLogAspect(AuditRecorder recorder) {
        return new AuditLogAspect(recorder);
    }
}