package cn.tolim.brainid.core.security.config;

import java.time.Clock;

import cn.dev33.satoken.stp.StpInterface;
import cn.tolim.brainid.core.security.access.SecurityAccess;
import cn.tolim.brainid.core.security.aspect.PermissionAspect;
import cn.tolim.brainid.core.security.permission.RepositoryRolePermissionSource;
import cn.tolim.brainid.core.security.permission.RolePermissionSource;
import cn.tolim.brainid.core.security.permission.SaTokenPermissionAdapter;
import cn.tolim.brainid.core.security.persistence.AccountMapper;
import cn.tolim.brainid.core.security.persistence.AccountRoleMapper;
import cn.tolim.brainid.core.security.persistence.MybatisRolePermissionRepository;
import cn.tolim.brainid.core.security.persistence.PermissionMapper;
import cn.tolim.brainid.core.security.persistence.RoleMapper;
import cn.tolim.brainid.core.security.persistence.RolePermissionMapper;
import cn.tolim.brainid.core.security.repository.RolePermissionRepository;
import cn.tolim.brainid.core.session.login.LoginSessions;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FullyQualifiedAnnotationBeanNameGenerator;

@Configuration(proxyBeanMethods = false)
@MapperScan(basePackageClasses = RoleMapper.class,
        nameGenerator = FullyQualifiedAnnotationBeanNameGenerator.class)
public class SecurityConfiguration {

    @Bean
    @ConditionalOnMissingBean(Clock.class)
    public Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    @ConditionalOnMissingBean(RolePermissionRepository.class)
    public RolePermissionRepository rolePermissionRepository(
            RoleMapper roles,
            PermissionMapper permissions,
            AccountRoleMapper accountRoles,
            RolePermissionMapper rolePermissions,
            AccountMapper accounts) {
        return new MybatisRolePermissionRepository(roles, permissions, accountRoles, rolePermissions, accounts);
    }

    @Bean
    @ConditionalOnMissingBean(RolePermissionSource.class)
    public RolePermissionSource rolePermissionSource(RolePermissionRepository repository) {
        return new RepositoryRolePermissionSource(repository);
    }

    @Bean
    public StpInterface stpInterface(RolePermissionSource source) {
        return new SaTokenPermissionAdapter(source);
    }

    @Bean
    public SecurityAccess securityAccess(LoginSessions sessions) {
        return new SecurityAccess(sessions);
    }

    @Bean
    public PermissionAspect permissionAspect(SecurityAccess access) {
        return new PermissionAspect(access);
    }
}