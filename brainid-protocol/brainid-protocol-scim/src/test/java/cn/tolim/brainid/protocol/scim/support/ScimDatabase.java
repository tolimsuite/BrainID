package cn.tolim.brainid.protocol.scim.support;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Statement;

import cn.tolim.brainid.communal.core.id.SnowflakeIdGenerator;
import cn.tolim.brainid.communal.data.config.AuditFieldHandler;
import cn.tolim.brainid.communal.data.config.SnowflakeIdentifierGenerator;
import cn.tolim.brainid.core.identity.persistence.AccountMapper;
import cn.tolim.brainid.core.identity.persistence.IdentityBindingMapper;
import cn.tolim.brainid.core.identity.persistence.PasswordCredentialMapper;
import cn.tolim.brainid.protocol.scim.persistence.ScimUserAttributeMapper;
import cn.tolim.brainid.core.tenant.persistence.OrgUnitMapper;
import cn.tolim.brainid.core.tenant.persistence.OrgUnitMemberMapper;
import cn.tolim.brainid.core.tenant.persistence.TenantMapper;
import cn.tolim.brainid.core.tenant.persistence.TenantMemberMapper;
import cn.tolim.brainid.communal.test.db.TestPostgres;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.OptimisticLockerInnerInterceptor;
import com.baomidou.mybatisplus.spring.MybatisSqlSessionFactoryBean;
import org.apache.ibatis.datasource.pooled.PooledDataSource;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;

public final class ScimDatabase implements AutoCloseable {

    private static final long NODE_ID = 7;

    private final TestPostgres postgres = new TestPostgres();
    private PooledDataSource dataSource;
    private SqlSessionFactory sqlSessionFactory;

    public void start() throws Exception {
        postgres.migrate(Path.of(System.getProperty("brainid.db.dir")));
        dataSource = new PooledDataSource(
                "org.postgresql.Driver",
                postgres.jdbcUrl(),
                postgres.username(),
                postgres.password());
        sqlSessionFactory = buildSqlSessionFactory();
    }

    public SqlSession openSession() {
        return sqlSessionFactory.openSession(true);
    }

    public void clear() throws Exception {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            statement.executeUpdate("truncate table brainid_scim_user_attributes,"
                    + " brainid_org_unit_members, brainid_org_units, brainid_tenant_members,"
                    + " brainid_identity_bindings, brainid_account_credentials, brainid_accounts,"
                    + " brainid_tenants cascade");
        }
    }

    @Override
    public void close() {
        postgres.close();
    }

    private SqlSessionFactory buildSqlSessionFactory() throws Exception {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        interceptor.addInnerInterceptor(new OptimisticLockerInnerInterceptor());
        MybatisConfiguration configuration = new MybatisConfiguration();
        configuration.addInterceptor(interceptor);

        GlobalConfig globalConfig = new GlobalConfig()
                .setBanner(false)
                .setDbConfig(new GlobalConfig.DbConfig())
                .setIdentifierGenerator(new SnowflakeIdentifierGenerator(new SnowflakeIdGenerator(NODE_ID)))
                .setMetaObjectHandler(new AuditFieldHandler());

        MybatisSqlSessionFactoryBean factoryBean = new MybatisSqlSessionFactoryBean();
        factoryBean.setDataSource(dataSource);
        factoryBean.setConfiguration(configuration);
        factoryBean.setGlobalConfig(globalConfig);
        factoryBean.setTransactionFactory(new JdbcTransactionFactory());

        SqlSessionFactory factory = factoryBean.getObject();
        factory.getConfiguration().addMapper(AccountMapper.class);
        factory.getConfiguration().addMapper(PasswordCredentialMapper.class);
        factory.getConfiguration().addMapper(IdentityBindingMapper.class);
        factory.getConfiguration().addMapper(TenantMapper.class);
        factory.getConfiguration().addMapper(TenantMemberMapper.class);
        factory.getConfiguration().addMapper(OrgUnitMapper.class);
        factory.getConfiguration().addMapper(OrgUnitMemberMapper.class);
        factory.getConfiguration().addMapper(ScimUserAttributeMapper.class);
        return factory;
    }
}