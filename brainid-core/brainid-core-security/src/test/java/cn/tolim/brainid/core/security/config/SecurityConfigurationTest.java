package cn.tolim.brainid.core.security.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import javax.sql.DataSource;

import cn.dev33.satoken.stp.StpInterface;
import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.id.SnowflakeIdGenerator;
import cn.tolim.brainid.communal.data.config.AuditFieldHandler;
import cn.tolim.brainid.communal.data.config.SnowflakeIdentifierGenerator;
import cn.tolim.brainid.core.security.SecurityPostgresTestSupport;
import cn.tolim.brainid.core.security.access.SecurityAccess;
import cn.tolim.brainid.core.security.aspect.PermissionAspect;
import cn.tolim.brainid.core.security.error.SecurityErrorCodes;
import cn.tolim.brainid.core.security.permission.RepositoryRolePermissionSource;
import cn.tolim.brainid.core.security.permission.RolePermissionSource;
import cn.tolim.brainid.core.security.permission.SaTokenPermissionAdapter;
import cn.tolim.brainid.core.security.persistence.MybatisRolePermissionRepository;
import cn.tolim.brainid.core.security.repository.RolePermissionRepository;
import cn.tolim.brainid.core.security.role.Permission;
import cn.tolim.brainid.core.security.role.Role;
import cn.tolim.brainid.core.security.role.RoleStatus;
import cn.tolim.brainid.core.session.login.LoginSessions;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.baomidou.mybatisplus.spring.MybatisSqlSessionFactoryBean;
import org.apache.ibatis.session.SqlSessionFactory;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

class SecurityConfigurationTest extends SecurityPostgresTestSupport {

    private static final long ACCOUNT_ID = 42L;
    private static final long WIRED_ACCOUNT_ID = 9100L;

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(TestInfrastructure.class)
            .withBean(LoginSessions.class, LoginSessions::new)
            .withBean(RolePermissionRepository.class, FixedRolePermissionRepository::new);

    @Test
    void resolvesGrantsThroughTheDefaultMybatisRepository() throws SQLException {
        clearTables();
        insertAccount(WIRED_ACCOUNT_ID, "wired-user");

        new ApplicationContextRunner()
                .withUserConfiguration(TestInfrastructure.class)
                .withBean(LoginSessions.class, LoginSessions::new)
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    RolePermissionRepository repository = context.getBean(RolePermissionRepository.class);
                    assertThat(repository).isInstanceOf(MybatisRolePermissionRepository.class);

                    Role role = repository.createRole("auditor", "Auditor");
                    Permission permission =
                            repository.createPermission("audit:read", "Read audit", "audit", "read");
                    repository.assignRoleToAccount(WIRED_ACCOUNT_ID, role.id());
                    repository.grantPermissionToRole(role.id(), permission.id());

                    RolePermissionSource source = context.getBean(RolePermissionSource.class);
                    assertThat(source.roles(String.valueOf(WIRED_ACCOUNT_ID))).containsExactly("auditor");
                    assertThat(source.permissions(String.valueOf(WIRED_ACCOUNT_ID))).containsExactly("audit:read");

                    assertThatExceptionOfType(ConflictException.class)
                            .isThrownBy(() -> repository.createRole("auditor", "Duplicate auditor"))
                            .satisfies(exception ->
                                    assertThat(exception.getCode()).isEqualTo(SecurityErrorCodes.ROLE_CODE_TAKEN));
                });
    }

    @Test
    void registersRepositoryBackedSourceAndSecurityBeans() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).hasSingleBean(RolePermissionRepository.class);
            assertThat(context).hasSingleBean(RolePermissionSource.class);
            assertThat(context).hasSingleBean(StpInterface.class);
            assertThat(context).hasSingleBean(SecurityAccess.class);
            assertThat(context).hasSingleBean(PermissionAspect.class);
            assertThat(context.getBean(RolePermissionSource.class))
                    .isInstanceOf(RepositoryRolePermissionSource.class);
            assertThat(context.getBean(StpInterface.class)).isInstanceOf(SaTokenPermissionAdapter.class);

            RolePermissionSource source = context.getBean(RolePermissionSource.class);

            assertThat(source.permissions(String.valueOf(ACCOUNT_ID))).containsExactly("user:read");
            assertThat(source.roles(String.valueOf(ACCOUNT_ID))).containsExactly("admin");
            assertThat(source.permissions("user-1")).isEmpty();
            assertThat(source.roles("user-1")).isEmpty();
        });
    }

    @Test
    void backsOffDefaultSourceWhenSourceProvided() {
        RolePermissionSource provided = new FixedRolePermissionSource();

        runner.withBean(RolePermissionSource.class, () -> provided)
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasSingleBean(RolePermissionSource.class);
                    assertThat(context.getBean(RolePermissionSource.class)).isSameAs(provided);
                });
    }

    @Configuration(proxyBeanMethods = false)
    @Import(SecurityConfiguration.class)
    static class TestInfrastructure {

        @Bean
        DataSource dataSource() {
            return dataSource;
        }

        @Bean
        SqlSessionFactory sqlSessionFactory(DataSource dataSource) throws Exception {
            GlobalConfig globalConfig = new GlobalConfig()
                    .setBanner(false)
                    .setDbConfig(new GlobalConfig.DbConfig())
                    .setIdentifierGenerator(new SnowflakeIdentifierGenerator(new SnowflakeIdGenerator(NODE_ID)))
                    .setMetaObjectHandler(new AuditFieldHandler());

            MybatisSqlSessionFactoryBean factoryBean = new MybatisSqlSessionFactoryBean();
            factoryBean.setDataSource(dataSource);
            factoryBean.setConfiguration(new MybatisConfiguration());
            factoryBean.setGlobalConfig(globalConfig);
            factoryBean.setTransactionFactory(new JdbcTransactionFactory());
            return factoryBean.getObject();
        }
    }

    private static final class FixedRolePermissionSource implements RolePermissionSource {

        @Override
        public List<String> permissions(String loginId) {
            return List.of("user:read");
        }

        @Override
        public List<String> roles(String loginId) {
            return List.of("admin");
        }
    }

    private static final class FixedRolePermissionRepository implements RolePermissionRepository {

        @Override
        public List<Permission> findPermissionsByAccountId(long accountId) {
            if (accountId != ACCOUNT_ID) {
                return List.of();
            }
            return List.of(new Permission(
                    1L, "user:read", "Read user", "user", "read", 0, Instant.EPOCH, Instant.EPOCH));
        }

        @Override
        public List<Role> findRolesByAccountId(long accountId) {
            if (accountId != ACCOUNT_ID) {
                return List.of();
            }
            return List.of(new Role(1L, "admin", "Administrator", RoleStatus.ACTIVE, 0,
                    Instant.EPOCH, Instant.EPOCH));
        }

        @Override
        public List<Role> listRoles() {
            throw new UnsupportedOperationException();
        }

        @Override
        public Optional<Role> findRoleByCode(String code) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Role createRole(String code, String name) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Permission createPermission(String code, String name, String resource, String action) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void assignRoleToAccount(long accountId, long roleId) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void grantPermissionToRole(long roleId, long permissionId) {
            throw new UnsupportedOperationException();
        }
    }
}