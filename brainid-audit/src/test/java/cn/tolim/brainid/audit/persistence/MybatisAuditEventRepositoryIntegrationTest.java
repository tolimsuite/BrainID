package cn.tolim.brainid.audit.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

import cn.tolim.brainid.audit.event.AuditEvent;
import cn.tolim.brainid.audit.event.AuditEventCodes;
import cn.tolim.brainid.audit.event.AuditEventDraft;
import cn.tolim.brainid.audit.event.AuditOutcome;
import cn.tolim.brainid.audit.repository.AuditEventRepository;
import cn.tolim.brainid.audit.repository.AuditQuery;
import cn.tolim.brainid.audit.service.AuditRecorder;
import cn.tolim.brainid.communal.context.request.RequestContext;
import cn.tolim.brainid.communal.context.scope.RequestContexts;
import cn.tolim.brainid.communal.core.id.SnowflakeIdGenerator;
import cn.tolim.brainid.communal.data.config.SnowflakeIdentifierGenerator;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.baomidou.mybatisplus.spring.MybatisSqlSessionFactoryBean;
import liquibase.Contexts;
import liquibase.LabelExpression;
import liquibase.Liquibase;
import liquibase.database.Database;
import liquibase.database.DatabaseFactory;
import liquibase.database.jvm.JdbcConnection;
import liquibase.resource.DirectoryResourceAccessor;
import org.apache.ibatis.datasource.pooled.PooledDataSource;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

class MybatisAuditEventRepositoryIntegrationTest {

    private static final long NODE_ID = 7;
    private static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"));

    private static PooledDataSource dataSource;
    private static SqlSessionFactory sqlSessionFactory;

    private SqlSession session;
    private AuditEventRepository repository;
    private AuditRecorder recorder;

    @BeforeAll
    static void startDatabase() throws Exception {
        POSTGRES.start();
        migrateSchema();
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
    void setUp() throws Exception {
        clearTable();
        session = sqlSessionFactory.openSession(true);
        repository = new MybatisAuditEventRepository(session.getMapper(AuditEventMapper.class));
        recorder = new AuditRecorder(repository);
    }

    @AfterEach
    void tearDown() {
        session.close();
    }

    @Test
    void recordsEventWithRequestContextAndPersistsEveryField() throws Exception {
        AuditEvent recorded = RequestContexts.call(
                new RequestContext("trace-1", "203.0.113.7", "actor-1"),
                () -> recorder.record(
                        AuditEventCodes.LOGIN_SUCCEEDED,
                        AuditOutcome.SUCCESS,
                        "account",
                        "42",
                        Map.of("method", "password")));

        assertThat(recorded.id()).isPositive();
        assertThat(recorded.occurredAt()).isNotNull();
        assertThat(recorded.traceId()).isEqualTo("trace-1");
        assertThat(recorded.actorId()).isEqualTo("actor-1");
        assertThat(recorded.eventCode()).isEqualTo(AuditEventCodes.LOGIN_SUCCEEDED);
        assertThat(recorded.targetType()).isEqualTo("account");
        assertThat(recorded.targetId()).isEqualTo("42");
        assertThat(recorded.outcome()).isEqualTo(AuditOutcome.SUCCESS);

        AuditEvent loaded = repository.find(recorded.id()).orElseThrow();
        assertThat(loaded.id()).isEqualTo(recorded.id());
        assertThat(loaded.occurredAt()).isEqualTo(recorded.occurredAt().truncatedTo(ChronoUnit.MICROS));
        assertThat(loaded.traceId()).isEqualTo("trace-1");
        assertThat(loaded.actorId()).isEqualTo("actor-1");
        assertThat(loaded.eventCode()).isEqualTo(AuditEventCodes.LOGIN_SUCCEEDED);
        assertThat(loaded.targetType()).isEqualTo("account");
        assertThat(loaded.targetId()).isEqualTo("42");
        assertThat(loaded.outcome()).isEqualTo(AuditOutcome.SUCCESS);
        assertThat(loaded.details()).containsEntry("method", "password");
    }

    @Test
    void recordsWithoutRequestContextLeavingCorrelationFieldsNull() {
        AuditEvent recorded = recorder.record(
                AuditEventCodes.LOGIN_FAILED, AuditOutcome.FAILURE, "account", "unknown", Map.of());

        assertThat(recorded.traceId()).isNull();
        assertThat(recorded.actorId()).isNull();

        AuditEvent loaded = repository.find(recorded.id()).orElseThrow();
        assertThat(loaded.traceId()).isNull();
        assertThat(loaded.actorId()).isNull();
    }

    @Test
    void findsNothingForUnknownId() {
        assertThat(repository.find(999_999L)).isEmpty();
    }

    @Test
    void recordsEmptyDetailsWhenNoneProvided() {
        AuditEvent recorded = recorder.record(
                AuditEventCodes.TOKEN_REVOKED, AuditOutcome.SUCCESS, "token", "t-1", null);

        AuditEvent loaded = repository.find(recorded.id()).orElseThrow();
        assertThat(loaded.details()).isEmpty();
    }

    @Test
    void roundTripsNestedDetails() {
        Map<String, Object> details = Map.of(
                "provider", "feishu",
                "roles", List.of("admin", "auditor"),
                "context", Map.of("ip", "203.0.113.7", "mfa", true));

        AuditEvent recorded = recorder.record(
                AuditEventCodes.PERMISSION_CHANGED, AuditOutcome.SUCCESS, "account", "42", details);

        AuditEvent loaded = repository.find(recorded.id()).orElseThrow();
        assertThat(loaded.details()).isEqualTo(details);
    }

    @Test
    void searchesAcrossEventCodesAndKeywordAndCountsMatches() {
        recorder.record(AuditEventCodes.LOGIN_SUCCEEDED, AuditOutcome.SUCCESS,
                "account", "42", Map.of("method", "password"));
        recorder.record(AuditEventCodes.LOGIN_FAILED, AuditOutcome.FAILURE,
                "account", "7", Map.of("reason", "BAD_CREDENTIALS"));
        recorder.record(AuditEventCodes.PERMISSION_CHANGED, AuditOutcome.SUCCESS,
                "account", "42", Map.of());

        AuditQuery byCodes = new AuditQuery(null, null, null, null, null, 10, null,
                List.of(AuditEventCodes.LOGIN_SUCCEEDED, AuditEventCodes.LOGIN_FAILED), null);
        assertThat(repository.search(byCodes)).extracting(AuditEvent::eventCode)
                .containsExactly(AuditEventCodes.LOGIN_FAILED, AuditEventCodes.LOGIN_SUCCEEDED);
        assertThat(repository.count(byCodes)).isEqualTo(2);

        AuditQuery byKeyword = new AuditQuery(null, null, null, null, null, 10, null,
                null, "bad_credentials");
        assertThat(repository.search(byKeyword)).extracting(AuditEvent::eventCode)
                .containsExactly(AuditEventCodes.LOGIN_FAILED);
        assertThat(repository.count(byKeyword)).isEqualTo(1);

        AuditQuery byEventCodeKeyword = new AuditQuery(null, null, null, null, null, 10, null,
                null, "PERMISSION");
        assertThat(repository.search(byEventCodeKeyword)).extracting(AuditEvent::eventCode)
                .containsExactly(AuditEventCodes.PERMISSION_CHANGED);

        AuditQuery paged = new AuditQuery(null, null, null, null, null, 1, 1,
                List.of(AuditEventCodes.LOGIN_SUCCEEDED, AuditEventCodes.LOGIN_FAILED), null);
        assertThat(repository.search(paged)).extracting(AuditEvent::eventCode)
                .containsExactly(AuditEventCodes.LOGIN_SUCCEEDED);
        assertThat(repository.count(paged)).isEqualTo(2);
    }

    @Test
    void rejectsBlankEventCode() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> recorder.record(" ", AuditOutcome.SUCCESS, "account", "42", Map.of()))
                .withMessage("eventCode must not be blank");
    }

    @Test
    void rejectsNullOutcome() {
        assertThatNullPointerException()
                .isThrownBy(() -> recorder.record(AuditEventCodes.LOGIN_FAILED, null, "account", "42", Map.of()))
                .withMessage("outcome must not be null");
    }

    @Test
    void searchFiltersByEveryCriterion() {
        Instant from = Instant.parse("2026-01-02T00:00:00Z");
        Instant to = from.plusSeconds(10);
        append(from.minusSeconds(1), AuditEventCodes.LOGIN_SUCCEEDED, AuditOutcome.SUCCESS, "actor-1");
        append(from.plusSeconds(10), AuditEventCodes.LOGIN_FAILED, AuditOutcome.FAILURE, "actor-1");
        append(from.plusSeconds(20), AuditEventCodes.LOGIN_SUCCEEDED, AuditOutcome.SUCCESS, "actor-2");
        append(from.plusSeconds(30), AuditEventCodes.LOGIN_SUCCEEDED, AuditOutcome.SUCCESS, "actor-1");
        append(from.plusSeconds(40), AuditEventCodes.LOGIN_SUCCEEDED, AuditOutcome.SUCCESS, "actor-1");
        AuditEvent matching =
                append(from.plusSeconds(5), AuditEventCodes.LOGIN_SUCCEEDED, AuditOutcome.SUCCESS, "actor-1");

        List<AuditEvent> found = repository.search(new AuditQuery(
                "actor-1", AuditEventCodes.LOGIN_SUCCEEDED, AuditOutcome.SUCCESS, from, to, 10, null));

        assertThat(found).extracting(AuditEvent::id).containsExactly(matching.id());
    }

    @Test
    void searchReturnsNewestFirst() {
        Instant base = Instant.parse("2026-01-02T00:00:00Z");
        AuditEvent oldest = append(base, AuditEventCodes.LOGIN_SUCCEEDED, AuditOutcome.SUCCESS, "actor-1");
        AuditEvent middle =
                append(base.plusSeconds(5), AuditEventCodes.LOGIN_SUCCEEDED, AuditOutcome.SUCCESS, "actor-1");
        AuditEvent newest =
                append(base.plusSeconds(10), AuditEventCodes.LOGIN_SUCCEEDED, AuditOutcome.SUCCESS, "actor-1");

        List<AuditEvent> found = repository.search(new AuditQuery(null, null, null, null, null, 10, null));

        assertThat(found).extracting(AuditEvent::id).containsExactly(newest.id(), middle.id(), oldest.id());
    }

    @Test
    void searchBreaksTimestampTiesByNewestIdFirst() {
        Instant at = Instant.parse("2026-01-02T00:00:00Z");
        AuditEvent first = append(at, AuditEventCodes.LOGIN_SUCCEEDED, AuditOutcome.SUCCESS, "actor-1");
        AuditEvent second = append(at, AuditEventCodes.LOGIN_FAILED, AuditOutcome.FAILURE, "actor-1");

        List<AuditEvent> found = repository.search(new AuditQuery(null, null, null, null, null, 10, null));

        assertThat(found).extracting(AuditEvent::id).containsExactly(second.id(), first.id());
    }

    @Test
    void searchAppliesLimitAndOffset() {
        Instant base = Instant.parse("2026-01-02T00:00:00Z");
        for (int i = 0; i < 5; i++) {
            append(base.plusSeconds(i), AuditEventCodes.LOGIN_SUCCEEDED, AuditOutcome.SUCCESS, "actor-1");
        }

        List<AuditEvent> firstPage = repository.search(new AuditQuery(null, null, null, null, null, 2, null));
        List<AuditEvent> secondPage = repository.search(new AuditQuery(null, null, null, null, null, 2, 2));

        assertThat(firstPage).extracting(AuditEvent::occurredAt)
                .containsExactly(base.plusSeconds(4), base.plusSeconds(3));
        assertThat(secondPage).extracting(AuditEvent::occurredAt)
                .containsExactly(base.plusSeconds(2), base.plusSeconds(1));
    }

    @Test
    void searchReturnsEmptyListWhenNothingMatches() {
        append(Instant.parse("2026-01-02T00:00:00Z"), AuditEventCodes.LOGIN_SUCCEEDED, AuditOutcome.SUCCESS,
                "actor-1");

        List<AuditEvent> found =
                repository.search(new AuditQuery("actor-9", null, null, null, null, 10, null));

        assertThat(found).isEmpty();
    }

    private AuditEvent append(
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

    private static void migrateSchema() throws Exception {
        Path dbDirectory = Path.of(System.getProperty("brainid.db.dir"));
        Connection connection = DriverManager.getConnection(
                POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
        Database database = DatabaseFactory.getInstance()
                .findCorrectDatabaseImplementation(new JdbcConnection(connection));
        try (DirectoryResourceAccessor accessor = new DirectoryResourceAccessor(dbDirectory);
             Liquibase liquibase = new Liquibase("changelog.yaml", accessor, database)) {
            liquibase.update(new Contexts(), new LabelExpression());
        }
    }

    private static void clearTable() throws Exception {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            statement.executeUpdate("truncate table brainid_audit_events");
        }
    }
}