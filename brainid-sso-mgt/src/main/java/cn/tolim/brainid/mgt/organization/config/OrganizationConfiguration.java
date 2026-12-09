package cn.tolim.brainid.mgt.organization.config;

import cn.tolim.brainid.audit.service.AuditRecorder;
import cn.tolim.brainid.core.session.login.LoginSessions;
import cn.tolim.brainid.mgt.organization.persistence.OrganizationMapper;
import cn.tolim.brainid.mgt.organization.persistence.OrganizationMemberMapper;
import cn.tolim.brainid.mgt.organization.service.OrganizationService;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FullyQualifiedAnnotationBeanNameGenerator;

@Configuration(proxyBeanMethods = false)
@MapperScan(basePackageClasses = {OrganizationMapper.class, OrganizationMemberMapper.class},
        nameGenerator = FullyQualifiedAnnotationBeanNameGenerator.class)
public class OrganizationConfiguration {

    @Bean
    public OrganizationService organizationService(
            OrganizationMapper organizations,
            OrganizationMemberMapper members,
            LoginSessions sessions,
            AuditRecorder audit) {
        return new OrganizationService(organizations, members, sessions, audit);
    }
}