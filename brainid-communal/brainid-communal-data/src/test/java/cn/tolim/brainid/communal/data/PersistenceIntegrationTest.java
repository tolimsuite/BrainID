package cn.tolim.brainid.communal.data;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import cn.tolim.brainid.communal.core.id.SnowflakeIdGenerator;
import cn.tolim.brainid.communal.core.page.PageQuery;
import cn.tolim.brainid.communal.core.page.PageResult;
import cn.tolim.brainid.communal.data.config.AuditFieldHandler;
import cn.tolim.brainid.communal.data.config.SnowflakeIdentifierGenerator;
import cn.tolim.brainid.communal.data.pagination.Pagination;
import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.baomidou.mybatisplus.core.metadata.OrderItem;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.OptimisticLockerInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.MybatisSqlSessionFactoryBean;
import org.apache.ibatis.datasource.pooled.PooledDataSource;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

class PersistenceIntegrationTest {

    private static final long NODE_ID = 7;
    private static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"));

    private static PooledDataSource dataSource;
    private static SqlSessionFactory sqlSessionFactory;

    @BeforeAll
    static void startDatabase() throws Exception {
        POSTGRES.start();
        createSchema();
        dataSource = new PooledDataSource(
                "org.postgresql.Driver",
                POSTGRES.getJdbcUrl(),
                POSTGRES.getUsername(),
                POSTGRES.getPassword());
        sqlSessionFactory = buildSqlSessionFactory();
    }

    @AfterAll
    static void stopDatabase() {
        POSTGRES.stop();
    }

    @BeforeEach
    void clearProbes() throws SQLException {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            statement.executeUpdate("truncate table brainid_data_probes");
        }
    }

    @Test
    void assignsPositiveUniqueIdsOnInsert() {
        List<Long> ids = List.of(
                insertProbe("first", Map.of()).getId(),
                insertProbe("second", Map.of()).getId(),
                insertProbe("third", Map.of()).getId());

        assertThat(ids).doesNotHaveDuplicates().isSorted();
        assertThat(ids).allSatisfy(id -> assertThat(id).isPositive());
    }

    @Test
    void fillsAuditTimestampsOnInsertAndUpdate() {
        ProbeEntity inserted = insertProbe("audited", Map.of());

        assertThat(inserted.getCreatedAt()).isNotNull();
        assertThat(inserted.getUpdatedAt()).isEqualTo(inserted.getCreatedAt());
        assertThat(inserted.getVersion()).isZero();
        Instant createdAt = inserted.getCreatedAt().truncatedTo(ChronoUnit.MICROS);

        ProbeEntity change = new ProbeEntity();
        change.setId(inserted.getId());
        change.setName("audited-updated");
        try (SqlSession session = sqlSessionFactory.openSession(true)) {
            assertThat(session.getMapper(ProbeMapper.class).updateById(change)).isEqualTo(1);
        }

        ProbeEntity reloaded = selectById(inserted.getId());
        assertThat(reloaded.getCreatedAt()).isEqualTo(createdAt);
        assertThat(reloaded.getUpdatedAt()).isAfter(reloaded.getCreatedAt());
    }

    @Test
    void roundTripsJsonbPayloadAndTimestamps() {
        Map<String, Object> payload = Map.of(
                "role", "admin",
                "levels", List.of("one", "two"),
                "profile", Map.of("age", 41, "active", true));
        ProbeEntity inserted = insertProbe("round-trip", payload);

        ProbeEntity loaded = selectById(inserted.getId());

        assertThat(loaded.getId()).isEqualTo(inserted.getId());
        assertThat(loaded.getName()).isEqualTo("round-trip");
        assertThat(loaded.getPayload())
                .containsEntry("role", "admin")
                .containsEntry("levels", List.of("one", "two"))
                .containsEntry("profile", Map.of("age", 41, "active", true));
        assertThat(loaded.getCreatedAt()).isEqualTo(inserted.getCreatedAt().truncatedTo(ChronoUnit.MICROS));
        assertThat(loaded.getUpdatedAt()).isEqualTo(inserted.getUpdatedAt().truncatedTo(ChronoUnit.MICROS));
        assertThat(loaded.getVersion()).isZero();
    }

    @Test
    void selectsSecondPageAndReportsTotal() {
        List<Long> ids = new ArrayList<>();
        for (int index = 0; index < 5; index++) {
            ids.add(insertProbe("probe-" + index, Map.of("index", index)).getId());
        }

        Page<ProbeEntity> page = Pagination.toPage(new PageQuery(2, 2));
        page.addOrder(OrderItem.asc("id"));

        Page<ProbeEntity> loaded;
        try (SqlSession session = sqlSessionFactory.openSession(true)) {
            loaded = session.getMapper(ProbeMapper.class).selectPage(page, null);
        }

        assertThat(loaded.getRecords()).extracting(ProbeEntity::getId).containsExactly(ids.get(2), ids.get(3));
        assertThat(loaded.getCurrent()).isEqualTo(2);
        assertThat(loaded.getSize()).isEqualTo(2);
        assertThat(loaded.getTotal()).isEqualTo(5);
        assertThat(loaded.getPages()).isEqualTo(3);

        PageResult<ProbeEntity> result = Pagination.toResult(loaded);
        assertThat(result.items()).hasSize(2);
        assertThat(result.page()).isEqualTo(2);
        assertThat(result.size()).isEqualTo(2);
        assertThat(result.total()).isEqualTo(5);
        assertThat(result.hasNext()).isTrue();
    }

    @Test
    void enforcesOptimisticLockingOnUpdate() {
        ProbeEntity inserted = insertProbe("locked", Map.of());
        ProbeEntity stale = selectById(inserted.getId());
        ProbeEntity current = selectById(inserted.getId());

        current.setName("current");
        try (SqlSession session = sqlSessionFactory.openSession(true)) {
            assertThat(session.getMapper(ProbeMapper.class).updateById(current)).isEqualTo(1);
        }

        ProbeEntity updated = selectById(inserted.getId());
        assertThat(updated.getVersion()).isEqualTo(1);
        assertThat(updated.getName()).isEqualTo("current");

        stale.setName("stale");
        try (SqlSession session = sqlSessionFactory.openSession(true)) {
            assertThat(session.getMapper(ProbeMapper.class).updateById(stale)).isZero();
        }

        ProbeEntity afterStale = selectById(inserted.getId());
        assertThat(afterStale.getVersion()).isEqualTo(1);
        assertThat(afterStale.getName()).isEqualTo("current");
    }

    private static SqlSessionFactory buildSqlSessionFactory() throws Exception {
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

    private static void createSchema() throws SQLException {
        try (Connection connection = DriverManager.getConnection(
                POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
             Statement statement = connection.createStatement()) {
            statement.execute("""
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
    }

    private static ProbeEntity insertProbe(String name, Map<String, Object> payload) {
        ProbeEntity entity = new ProbeEntity();
        entity.setName(name);
        entity.setPayload(payload);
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
}