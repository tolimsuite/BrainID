package cn.tolim.brainid.mgt.user.config;

import cn.tolim.brainid.audit.service.AuditRecorder;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.core.authn.password.PasswordPolicy;
import cn.tolim.brainid.core.identity.repository.LocalAccountProvisioning;
import cn.tolim.brainid.core.identity.repository.LocalIdentityRepository;
import cn.tolim.brainid.core.session.login.LoginSessions;
import cn.tolim.brainid.mgt.organization.persistence.OrganizationMapper;
import cn.tolim.brainid.mgt.user.persistence.UserAdminMapper;
import cn.tolim.brainid.mgt.user.service.UserAdminService;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FullyQualifiedAnnotationBeanNameGenerator;

@Configuration(proxyBeanMethods = false)
@MapperScan(basePackageClasses = UserAdminMapper.class,
        nameGenerator = FullyQualifiedAnnotationBeanNameGenerator.class)
public class UserAdminConfiguration {

    @Bean
    public UserAdminService userAdminService(
            UserAdminMapper users,
            OrganizationMapper organizations,
            LocalIdentityRepository identities,
            @Qualifier("localAccountProvisioning") LocalAccountProvisioning accounts,
            PasswordPolicy passwordPolicy,
            CryptoFacade crypto,
            LoginSessions sessions,
            AuditRecorder audit) {
        return new UserAdminService(
                users, organizations, identities, accounts, passwordPolicy, crypto, sessions, audit);
    }
}