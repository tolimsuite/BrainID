package cn.tolim.brainid.communal.data.entity;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Map;

import cn.tolim.brainid.communal.core.id.SnowflakeIdGenerator;
import cn.tolim.brainid.communal.data.ProbeEntity;
import cn.tolim.brainid.communal.data.ProbeMapper;
import cn.tolim.brainid.communal.data.config.AuditFieldHandler;
import cn.tolim.brainid.communal.data.config.SnowflakeIdentifierGenerator;
import cn.tolim.brainid.communal.test.db.TestPostgres;
import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.OptimisticLockerInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import com.baomidou.mybatisplus.spring.MybatisSqlSessionFactoryBean;
import org.apache.ibatis.datasource.pooled.PooledDataSource;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class BaseEntitySoftDeleteIntegrationTest {

    private static final long NODE_ID = 7;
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
    void clearProbes() throws SQLException {
        execute("truncate table brainid_data_probes");
    }

    @Test
    void insertsWithDatabaseDefaultInsteadOfNullDeleted() throws SQLException {
        ProbeEntity inserted = insertProbe("default-deleted");

        assertThat(inserted.getDeleted()).isNull();
        assertThat(storedDeleted(inserted.getId())).isFalse();
        assertThat(selectById(inserted.getId()).getDeleted()).isFalse();
    }

    @Test
    void hidesLogicallyDeletedRowWithoutRemovingIt() throws SQLException {
        ProbeEntity inserted = insertProbe("soft-deleted");

        try (SqlSession session = sqlSessionFactory.openSession(true)) {
            assertThat(session.getMapper(ProbeMapper.class).deleteById(inserted.getId())).isEqualTo(1);
        }

        assertThat(selectById(inserted.getId())).isNull();
        assertThat(storedDeleted(inserted.getId())).isTrue();
        assertThat(storedRowCount()).isEqualTo(1);
    }

    private static SqlSessionFactory buildSqlSessionFactory(PooledDataSource dataSource) throws Exception {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        interceptor.addInnerInterceptor(new PaginationInnerInterceptor(DbType.POSTGRE_SQL));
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
        factory.getConfiguration().addMapper(ProbeMapper.class);
        return factory;
    }

    private static void createProbeTable() throws SQLException {
        execute("""
                create table brainid_data_probes (
                    id bigint primary key,
                    name text not null,
                    payload jsonb,
                    version integer not null default 0,
                    created_at timestamptz not null,
                    updated_at timestamptz not null,
                    deleted boolean not null default false
                )
                """);
    }

    private static ProbeEntity insertProbe(String name) {
        ProbeEntity entity = new ProbeEntity();
        entity.setName(name);
        entity.setPayload(Map.of("kind", name));
        try (SqlSession session = sqlSessionFactory.openSession(true)) {
            session.getMapper(ProbeMapper.class).insert(entity);
        }
        return entity;
    }

    private static ProbeEntity selectById(Long id) {
        try (SqlSession session = sqlSessionFactory.openSession(true)) {
            return session.getMapper(ProbeMapper.class).selectById(id);
        }
    }

    private static boolean storedDeleted(Long id) throws SQLException {
        try (Connection connection = connect();
             PreparedStatement statement =
                     connection.prepareStatement("select deleted from brainid_data_probes where id = ?")) {
            statement.setLong(1, id);
            try (ResultSet result = statement.executeQuery()) {
                assertThat(result.next()).isTrue();
                return result.getBoolean(1);
            }
        }
    }

    private static long storedRowCount() throws SQLException {
        try (Connection connection = connect();
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("select count(*) from brainid_data_probes")) {
            assertThat(result.next()).isTrue();
            return result.getLong(1);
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
}