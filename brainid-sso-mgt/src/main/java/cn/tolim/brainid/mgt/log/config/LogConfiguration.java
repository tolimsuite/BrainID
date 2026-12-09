package cn.tolim.brainid.mgt.log.config;

import java.time.Clock;

import cn.tolim.brainid.audit.repository.AuditEventRepository;
import cn.tolim.brainid.core.identity.repository.LocalAccountProvisioning;
import cn.tolim.brainid.mgt.application.persistence.ApplicationAdminMapper;
import cn.tolim.brainid.mgt.log.persistence.SyncLogMapper;
import cn.tolim.brainid.mgt.log.service.AuditLogService;
import cn.tolim.brainid.mgt.log.service.SyncLogService;
import cn.tolim.brainid.mgt.organization.persistence.OrganizationMapper;
import cn.tolim.brainid.mgt.usergroup.persistence.UserGroupMapper;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FullyQualifiedAnnotationBeanNameGenerator;

@Configuration(proxyBeanMethods = false)
@MapperScan(basePackageClasses = SyncLogMapper.class,
        nameGenerator = FullyQualifiedAnnotationBeanNameGenerator.class)
public class LogConfiguration {

    @Bean
    public AuditLogService auditLogService(
            AuditEventRepository repository,
            @Qualifier("localAccountProvisioning") LocalAccountProvisioning accounts,
            ApplicationAdminMapper applications,
            OrganizationMapper organizations,
            UserGroupMapper groups,
            Clock clock) {
        return new AuditLogService(repository, accounts, applications, organizations, groups, clock);
    }

    @Bean
    public SyncLogService syncLogService(SyncLogMapper mapper, Clock clock) {
        return new SyncLogService(mapper, clock);
    }
}