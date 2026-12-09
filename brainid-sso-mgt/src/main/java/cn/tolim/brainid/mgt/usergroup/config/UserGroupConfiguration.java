package cn.tolim.brainid.mgt.usergroup.config;

import cn.tolim.brainid.audit.service.AuditRecorder;
import cn.tolim.brainid.core.identity.repository.LocalAccountProvisioning;
import cn.tolim.brainid.core.session.login.LoginSessions;
import cn.tolim.brainid.mgt.usergroup.persistence.UserGroupMapper;
import cn.tolim.brainid.mgt.usergroup.persistence.UserGroupMemberMapper;
import cn.tolim.brainid.mgt.usergroup.service.UserGroupService;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FullyQualifiedAnnotationBeanNameGenerator;

@Configuration(proxyBeanMethods = false)
@MapperScan(basePackageClasses = {UserGroupMapper.class, UserGroupMemberMapper.class},
        nameGenerator = FullyQualifiedAnnotationBeanNameGenerator.class)
public class UserGroupConfiguration {

    @Bean
    public UserGroupService userGroupService(
            UserGroupMapper groups,
            UserGroupMemberMapper members,
            @Qualifier("localAccountProvisioning") LocalAccountProvisioning accounts,
            LoginSessions sessions,
            AuditRecorder audit) {
        return new UserGroupService(groups, members, accounts, sessions, audit);
    }
}