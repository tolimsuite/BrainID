package cn.tolim.brainid.core.security;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;

import javax.sql.DataSource;

import cn.tolim.brainid.communal.core.id.SnowflakeIdGenerator;
import cn.tolim.brainid.communal.data.config.AuditFieldHandler;
import cn.tolim.brainid.communal.data.config.SnowflakeIdentifierGenerator;
import cn.tolim.brainid.core.security.persistence.AccountMapper;
import cn.tolim.brainid.core.security.persistence.AccountRoleMapper;
import cn.tolim.brainid.core.security.persistence.PermissionMapper;
import cn.tolim.brainid.core.security.persistence.RoleMapper;
import cn.tolim.brainid.core.security.persistence.RolePermissionMapper;
import cn.tolim.brainid.communal.test.db.TestPostgres;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.baomidou.mybatisplus.spring.MybatisSqlSessionFactoryBean;
import org.apache.ibatis.datasource.pooled.PooledDataSource;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.junit.jupiter.api.BeforeAll;

public abstract class SecurityPostgresTestSupport {

    protected static final long NODE_ID = 7;

    private static TestPostgres postgres;
    protected static PooledDataSource dataSource;
    private static SqlSessionFactory sqlSessionFactory;

    @BeforeAll
    static void startInfrastructure() throws Exception {
        if (postgres != null) {
            return;
        }
        // one container per test JVM; the Testcontainers reaper stops it
        postgres = new TestPostgres();
        postgres.migrate(Path.of(System.getProperty("brainid.db.dir")));
        dataSource = new PooledDataSource(
                "org.postgresql.Driver", postgres.jdbcUrl(), postgres.username(), postgres.password());
        sqlSessionFactory = buildSqlSessionFactory(dataSource);
    }

    protected static SqlSession openSession() {
        return sqlSessionFactory.openSession(true);
    }

    protected static void clearTables() throws SQLException {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            statement.executeUpdate("truncate table brainid_account_credentials, brainid_identity_bindings,"
                    + " brainid_account_roles, brainid_role_permissions, brainid_permissions, brainid_roles,"
                    + " brainid_accounts cascade");
        }
    }

    protected static void insertAccount(long id, String loginName) throws SQLException {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "insert into brainid_accounts (id, login_name, status, version, created_at, updated_at, deleted)"
                             + " values (?, ?, 'active', 0, now(), now(), false)")) {
            statement.setLong(1, id);
            statement.setString(2, loginName);
            statement.executeUpdate();
        }
    }

    protected static SqlSessionFactory buildSqlSessionFactory(DataSource dataSource) throws Exception {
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

        SqlSessionFactory factory = factoryBean.getObject();
        factory.getConfiguration().addMapper(RoleMapper.class);
        factory.getConfiguration().addMapper(PermissionMapper.class);
        factory.getConfiguration().addMapper(AccountRoleMapper.class);
        factory.getConfiguration().addMapper(RolePermissionMapper.class);
        factory.getConfiguration().addMapper(AccountMapper.class);
        return factory;
    }
}