package cn.tolim.brainid.communal.data.support;

import cn.tolim.brainid.communal.data.account.service.AccountsService;
import cn.tolim.brainid.communal.data.account.service.impl.AccountsServiceImpl;
import cn.tolim.brainid.communal.data.apps.service.AppsFormBasedDetailsService;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import cn.tolim.brainid.communal.data.apps.service.impl.AppsFormBasedDetailsServiceImpl;
import cn.tolim.brainid.communal.data.apps.service.impl.AppsServiceImpl;
import cn.tolim.brainid.communal.data.access.service.AccessService;
import cn.tolim.brainid.communal.data.access.service.impl.AccessServiceImpl;
import cn.tolim.brainid.communal.data.authz.service.AuthzResourceService;
import cn.tolim.brainid.communal.data.authz.service.impl.AuthzResourceServiceImpl;
import cn.tolim.brainid.communal.data.authorization.EffectiveRoleService;
import cn.tolim.brainid.communal.data.idm.service.GroupMemberService;
import cn.tolim.brainid.communal.data.idm.service.GroupsService;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.communal.data.idm.service.impl.GroupMemberServiceImpl;
import cn.tolim.brainid.communal.data.idm.service.impl.GroupsServiceImpl;
import cn.tolim.brainid.communal.data.jpa.IJpaMapper;
import cn.tolim.brainid.communal.data.organization.service.OrganizationsCastService;
import cn.tolim.brainid.communal.data.organization.service.InstitutionsService;
import cn.tolim.brainid.communal.data.organization.service.impl.InstitutionsServiceImpl;
import cn.tolim.brainid.communal.data.organization.service.OrganizationsService;
import cn.tolim.brainid.communal.data.organization.service.impl.OrganizationsServiceImpl;
import cn.tolim.brainid.communal.data.permissions.service.PermissionRoleService;
import cn.tolim.brainid.communal.data.permissions.service.PermissionService;
import cn.tolim.brainid.communal.data.permissions.service.ResourcesService;
import cn.tolim.brainid.communal.data.permissions.service.RoleMemberService;
import cn.tolim.brainid.communal.data.permissions.service.RolesService;
import cn.tolim.brainid.communal.data.permissions.service.impl.PermissionRoleServiceImpl;
import cn.tolim.brainid.communal.data.permissions.service.impl.PermissionServiceImpl;
import cn.tolim.brainid.communal.data.permissions.service.impl.ResourcesServiceImpl;
import cn.tolim.brainid.communal.data.permissions.service.impl.RoleMemberServiceImpl;
import cn.tolim.brainid.communal.data.permissions.service.impl.RolesServiceImpl;
import cn.tolim.brainid.communal.data.synchronizer.service.SynchroAssociationService;
import cn.tolim.brainid.communal.data.synchronizer.service.impl.SynchroAssociationServiceImpl;
import org.apache.ibatis.session.SqlSessionFactory;
import org.mybatis.spring.SqlSessionFactoryBean;
import org.mybatis.spring.SqlSessionTemplate;
import org.mybatis.spring.mapper.MapperScannerConfigurer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;
import java.io.IOException;

import static org.mockito.Mockito.mock;

@Configuration(proxyBeanMethods = false)
public class PostgresTestConfiguration {

    @Bean
    DataSource dataSource() {
        return PostgresTestEnvironment.dataSource();
    }

    @Bean
    JdbcTemplate jdbcTemplate(DataSource dataSource) {
        return new JdbcTemplate(dataSource);
    }

    @Bean
    EffectiveRoleService effectiveRoleService(JdbcTemplate jdbcTemplate) {
        return new EffectiveRoleService(jdbcTemplate);
    }

    @Bean
    SqlSessionFactory sqlSessionFactory(DataSource dataSource) throws IOException {
        SqlSessionFactoryBean factoryBean = new SqlSessionFactoryBean();
        factoryBean.setDataSource(dataSource);
        factoryBean.setTypeAliasesPackage("cn.tolim.brainid.communal.data");
        Resource[] resources = new PathMatchingResourcePatternResolver()
                .getResources("classpath*:/mapper/xml/postgresql/*.xml");
        factoryBean.setMapperLocations(resources);
        try {
            return factoryBean.getObject();
        } catch (Exception exception) {
            throw new IllegalStateException("Unable to create test SqlSessionFactory", exception);
        }
    }

    @Bean
    SqlSessionTemplate sqlSessionTemplate(SqlSessionFactory sqlSessionFactory) {
        return new SqlSessionTemplate(sqlSessionFactory);
    }

    @Bean
    static MapperScannerConfigurer mapperScannerConfigurer() {
        MapperScannerConfigurer scanner = new MapperScannerConfigurer();
        scanner.setBasePackage("cn.tolim.brainid.communal.data");
        scanner.setMarkerInterface(IJpaMapper.class);
        scanner.setSqlSessionTemplateBeanName("sqlSessionTemplate");
        return scanner;
    }

    @Bean
    AccountsService accountsService() {
        return new AccountsServiceImpl();
    }

    @Bean
    AppsService appsService() {
        return new AppsServiceImpl();
    }

    @Bean
    AppsFormBasedDetailsService appsFormBasedDetailsService() {
        return new AppsFormBasedDetailsServiceImpl();
    }

    @Bean
    UserInfoService userInfoService() {
        return mock(UserInfoService.class);
    }

    @Bean
    GroupsService groupsService() {
        return new GroupsServiceImpl();
    }

    @Bean
    GroupMemberService groupMemberService() {
        return new GroupMemberServiceImpl();
    }

    @Bean
    RolesService rolesService() {
        return new RolesServiceImpl();
    }

    @Bean
    RoleMemberService roleMemberService() {
        return new RoleMemberServiceImpl();
    }

    @Bean
    PermissionService permissionService() {
        return new PermissionServiceImpl();
    }

    @Bean
    PermissionRoleService permissionRoleService() {
        return new PermissionRoleServiceImpl();
    }

    @Bean
    ResourcesService resourcesService() {
        return new ResourcesServiceImpl();
    }

    @Bean
    AccessService accessService() {
        return new AccessServiceImpl();
    }

    @Bean
    AuthzResourceService authzResourceService() {
        return new AuthzResourceServiceImpl();
    }

    @Bean
    SynchroAssociationService synchroAssociationService() {
        return new SynchroAssociationServiceImpl();
    }

    @Bean
    OrganizationsCastService organizationsCastService() {
        return mock(OrganizationsCastService.class);
    }

    @Bean
    InstitutionsService institutionsService() {
        return new InstitutionsServiceImpl();
    }

    @Bean
    OrganizationsService organizationsService() {
        return new OrganizationsServiceImpl();
    }
}
