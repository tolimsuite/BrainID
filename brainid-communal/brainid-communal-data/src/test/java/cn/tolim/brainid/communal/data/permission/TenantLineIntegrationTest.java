package cn.tolim.brainid.communal.data.permission;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.concurrent.Callable;

import cn.tolim.brainid.communal.context.request.RequestContext;
import cn.tolim.brainid.communal.context.scope.RequestContexts;
import cn.tolim.brainid.communal.core.id.SnowflakeIdGenerator;
import cn.tolim.brainid.communal.data.config.AuditFieldHandler;
import cn.tolim.brainid.communal.data.config.SnowflakeIdentifierGenerator;
import cn.tolim.brainid.communal.data.entity.BaseEntity;
import cn.tolim.brainid.communal.test.db.TestPostgres;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.TenantLineInnerInterceptor;
import com.baomidou.mybatisplus.spring.MybatisSqlSessionFactoryBean;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.datasource.pooled.PooledDataSource;
import org.apache.ibatis.exceptions.PersistenceException;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TenantLineIntegrationTest {

    private static final long NODE_ID = 7;
    private static final String PROBE_TABLE = "brainid_data_tenant_probes";
    private static final String NO_TENANT_MESSAGE =
            "brainid.data.permission tenant tables require a tenant id but the request context has none";
    private static final TestPostgres POSTGRES = new TestPostgres();

    private static SqlSessionFactory sqlSessionFactory;

    @BeforeAll
    static void startDatabase() throws Exception {
        POSTGRES.migrate(Path.of(System.getProperty("brainid.db.dir")));
        PooledDataSource dataSource = new PooledDataSource(
                "org.postgresql.Driver",
                POSTGRES.jdbcUrl(),
                POSTGRES.username(),
                POSTGRES.password());
        sqlSessionFactory = buildSqlSessionFactory(dataSource);
        createProbeTable();
    }

    @AfterAll
    static void stopDatabase() {
        POSTGRES.close();
    }

    @BeforeEach
    void clearTables() throws SQLException {
        execute("truncate table brainid_data_tenant_probes");
        execute("truncate table brainid_tenants cascade");
    }

    @Test
    void selectsOnlyRowsOfTheBoundTenant() throws Exception {
        insertRow(1L, "tenant-a", "alpha");
        insertRow(2L, "tenant-b", "beta");

        List<TenantProbeEntity> rows = inTenant("tenant-a", () -> {
            try (SqlSession session = sqlSessionFactory.openSession(true)) {
                return session.getMapper(TenantProbeMapper.class).selectList(null);
            }
        });

        assertThat(rows).extracting(TenantProbeEntity::getName).containsExactly("alpha");
    }

    @Test
    void writesTenantIdFromRequestContextOnInsert() throws Exception {
        TenantProbeEntity inserted = inTenant("tenant-a", () -> {
            TenantProbeEntity entity = new TenantProbeEntity();
            entity.setName("gamma");
            try (SqlSession session = sqlSessionFactory.openSession(true)) {
                session.getMapper(TenantProbeMapper.class).insert(entity);
            }
            return entity;
        });

        assertThat(inserted.getId()).isPositive();
        assertThat(storedTenantId(inserted.getId())).isEqualTo("tenant-a");
    }

    @Test
    void failsClosedWhenRequestContextHasNoTenantId() throws SQLException {
        insertRow(1L, "tenant-a", "alpha");

        assertThatExceptionOfType(PersistenceException.class)
                .isThrownBy(() -> {
                    try (SqlSession session = sqlSessionFactory.openSession(true)) {
                        session.getMapper(TenantProbeMapper.class).selectById(1L);
                    }
                })
                .withMessageContaining(NO_TENANT_MESSAGE)
                .withCauseInstanceOf(IllegalStateException.class);
    }

    @Test
    void leavesTablesOutsideTenantTableListUntouched() throws SQLException {
        execute("insert into brainid_tenants (id, code, name, status, version, created_at, updated_at) "
                + "values (1, 'acme', 'Acme', 'ACTIVE', 0, now(), now())");

        long tenants;
        try (SqlSession session = sqlSessionFactory.openSession(true)) {
            tenants = session.getMapper(TenantProbeMapper.class).countTenants();
        }

        assertThat(tenants).isEqualTo(1);
    }

    private static <T> T inTenant(String tenantId, Callable<T> action) throws Exception {
        return RequestContexts.call(new RequestContext("trace-1", null, "subject-1", tenantId), action);
    }

    private static SqlSessionFactory buildSqlSessionFactory(PooledDataSource dataSource) throws Exception {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        interceptor.addInnerInterceptor(
                new TenantLineInnerInterceptor(new RequestContextTenantLineHandler(List.of(PROBE_TABLE))));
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
        factory.getConfiguration().addMapper(TenantProbeMapper.class);
        return factory;
    }

    private static void createProbeTable() throws SQLException {
        execute("""
                create table brainid_data_tenant_probes (
                    id bigint primary key,
                    name text not null,
                    tenant_id text not null,
                    version integer not null default 0,
                    created_at timestamptz not null,
                    updated_at timestamptz not null,
                    deleted boolean not null default false
                )
                """);
    }

    private static void insertRow(long id, String tenantId, String name) throws SQLException {
        try (Connection connection = connect();
             PreparedStatement statement = connection.prepareStatement(
                     "insert into brainid_data_tenant_probes (id, name, tenant_id, version, created_at, updated_at) "
                             + "values (?, ?, ?, 0, now(), now())")) {
            statement.setLong(1, id);
            statement.setString(2, name);
            statement.setString(3, tenantId);
            statement.executeUpdate();
        }
    }

    private static String storedTenantId(Long id) throws SQLException {
        try (Connection connection = connect();
             PreparedStatement statement =
                     connection.prepareStatement("select tenant_id from brainid_data_tenant_probes where id = ?")) {
            statement.setLong(1, id);
            try (ResultSet result = statement.executeQuery()) {
                assertThat(result.next()).isTrue();
                return result.getString(1);
            }
        }
    }

    private static void execute(String sql) throws SQLException {
        try (Connection connection = connect();
             Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }

    private static Connection connect() throws SQLException {
        return DriverManager.getConnection(POSTGRES.jdbcUrl(), POSTGRES.username(), POSTGRES.password());
    }

    @TableName(PROBE_TABLE)
    static class TenantProbeEntity extends BaseEntity {

        private String name;

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }
    }

    interface TenantProbeMapper extends BaseMapper<TenantProbeEntity> {

        @Select("select count(*) from brainid_tenants")
        long countTenants();
    }
}