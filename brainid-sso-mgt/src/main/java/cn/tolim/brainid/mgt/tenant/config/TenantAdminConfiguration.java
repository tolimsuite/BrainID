package cn.tolim.brainid.mgt.tenant.config;

import cn.tolim.brainid.audit.service.AuditRecorder;
import cn.tolim.brainid.core.identity.repository.LocalIdentityRepository;
import cn.tolim.brainid.core.tenant.repository.TenantMemberRepository;
import cn.tolim.brainid.core.tenant.repository.TenantRepository;
import cn.tolim.brainid.mgt.tenant.persistence.TenantAdminMapper;
import cn.tolim.brainid.mgt.tenant.service.TenantAdminService;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FullyQualifiedAnnotationBeanNameGenerator;

@Configuration(proxyBeanMethods = false)
@MapperScan(basePackageClasses = TenantAdminMapper.class,
        nameGenerator = FullyQualifiedAnnotationBeanNameGenerator.class)
public class TenantAdminConfiguration {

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