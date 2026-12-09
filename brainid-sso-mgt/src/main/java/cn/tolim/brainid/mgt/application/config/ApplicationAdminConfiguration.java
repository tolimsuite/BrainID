package cn.tolim.brainid.mgt.application.config;

import cn.tolim.brainid.audit.service.AuditRecorder;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.mgt.application.persistence.ApplicationAccessMapper;
import cn.tolim.brainid.mgt.application.persistence.ApplicationAdminMapper;
import cn.tolim.brainid.mgt.application.persistence.ApplicationLinkMapper;
import cn.tolim.brainid.mgt.application.service.ApplicationAccessService;
import cn.tolim.brainid.mgt.application.service.ApplicationAdminService;
import cn.tolim.brainid.mgt.application.service.ApplicationLinkService;
import cn.tolim.brainid.core.identity.repository.LocalAccountProvisioning;
import cn.tolim.brainid.mgt.organization.persistence.OrganizationMapper;
import cn.tolim.brainid.mgt.usergroup.persistence.UserGroupMapper;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FullyQualifiedAnnotationBeanNameGenerator;

@Configuration(proxyBeanMethods = false)
@MapperScan(basePackageClasses = {ApplicationAdminMapper.class, ApplicationAccessMapper.class,
        ApplicationLinkMapper.class},
        nameGenerator = FullyQualifiedAnnotationBeanNameGenerator.class)
public class ApplicationAdminConfiguration {

    @Bean
    public ApplicationAdminService applicationAdminService(
            ApplicationAdminMapper applications,
            CryptoFacade crypto,
            AuditRecorder audit) {
        return new ApplicationAdminService(applications, crypto, audit);
    }

    @Bean
    public ApplicationAccessService applicationAccessService(
            ApplicationAdminMapper applications,
            ApplicationAccessMapper access,
            OrganizationMapper organizations,
            @Qualifier("localAccountProvisioning") LocalAccountProvisioning accounts,
            UserGroupMapper groups,
            AuditRecorder audit) {
        return new ApplicationAccessService(
                applications, access, organizations, accounts, groups, audit);
    }

    @Bean
    public ApplicationLinkService applicationLinkService(
            ApplicationAdminMapper applications,
            ApplicationLinkMapper links,
            AuditRecorder audit) {
        return new ApplicationLinkService(applications, links, audit);
    }
}