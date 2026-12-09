package cn.tolim.brainid.audit;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Statement;
import java.time.Instant;
import java.util.Map;

import cn.tolim.brainid.audit.event.AuditEvent;
import cn.tolim.brainid.audit.event.AuditEventDraft;
import cn.tolim.brainid.audit.event.AuditOutcome;
import cn.tolim.brainid.audit.persistence.AuditEventMapper;
import cn.tolim.brainid.audit.persistence.MybatisAuditEventRepository;
import cn.tolim.brainid.audit.repository.AuditEventRepository;
import cn.tolim.brainid.communal.core.id.SnowflakeIdGenerator;
import cn.tolim.brainid.communal.data.config.SnowflakeIdentifierGenerator;
import cn.tolim.brainid.communal.test.db.TestPostgres;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.baomidou.mybatisplus.spring.MybatisSqlSessionFactoryBean;
import org.apache.ibatis.datasource.pooled.PooledDataSource;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;

public abstract class PostgresAuditTestSupport {

    private static final long NODE_ID = 7;
    private static TestPostgres postgres;
    private static PooledDataSource dataSource;
    private static SqlSessionFactory sqlSessionFactory;

    protected SqlSession session;
    protected AuditEventRepository repository;

    @BeforeAll
    static void startDatabase() throws Exception {
        if (postgres != null) {
            return;
        }
        // one container per test JVM; the Testcontainers reaper stops it when the JVM exits
        postgres = new TestPostgres();
        postgres.migrate(Path.of(System.getProperty("brainid.db.dir")));
        dataSource = new PooledDataSource(
                "org.postgresql.Driver",
                postgres.jdbcUrl(),
                postgres.username(),
                postgres.password());
        sqlSessionFactory = buildSqlSessionFactory();
    }

    @BeforeEach
    void openSession() throws Exception {
        clearTable();
        session = sqlSessionFactory.openSession(true);
        repository = new MybatisAuditEventRepository(session.getMapper(AuditEventMapper.class));
    }

    @AfterEach
    void closeSession() {
        session.close();
    }

    protected AuditEvent append(
            Instant occurredAt,
            String eventCode,
            AuditOutcome outcome,
            String actorId) {
        return repository.append(new AuditEventDraft(
                occurredAt, null, actorId, eventCode, "account", "42", outcome, Map.of()));
    }

    private static SqlSessionFactory buildSqlSessionFactory() throws Exception {
        GlobalConfig globalConfig = new GlobalConfig()
                .setBanner(false)
                .setDbConfig(new GlobalConfig.DbConfig())
                .setIdentifierGenerator(new SnowflakeIdentifierGenerator(new SnowflakeIdGenerator(NODE_ID)));

        MybatisSqlSessionFactoryBean factoryBean = new MybatisSqlSessionFactoryBean();
        factoryBean.setDataSource(dataSource);
        factoryBean.setConfiguration(new MybatisConfiguration());
        factoryBean.setGlobalConfig(globalConfig);
        factoryBean.setTransactionFactory(new JdbcTransactionFactory());

        SqlSessionFactory factory = factoryBean.getObject();
        factory.getConfiguration().addMapper(AuditEventMapper.class);
        return factory;
    }

    private static void clearTable() throws Exception {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            statement.executeUpdate("truncate table brainid_audit_events");
        }
    }
}