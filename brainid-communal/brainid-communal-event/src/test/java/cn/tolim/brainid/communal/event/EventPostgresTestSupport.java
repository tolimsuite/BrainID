package cn.tolim.brainid.communal.event;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import cn.tolim.brainid.communal.core.id.SnowflakeIdGenerator;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.communal.data.config.AuditFieldHandler;
import cn.tolim.brainid.communal.data.config.SnowflakeIdentifierGenerator;
import cn.tolim.brainid.communal.event.domain.DomainEvent;
import cn.tolim.brainid.communal.event.domain.OutboxEvent;
import cn.tolim.brainid.communal.event.domain.WebhookSubscription;
import cn.tolim.brainid.communal.event.persistence.MybatisOutboxEventRepository;
import cn.tolim.brainid.communal.event.persistence.MybatisWebhookDeliveryRepository;
import cn.tolim.brainid.communal.event.persistence.MybatisWebhookSubscriptionRepository;
import cn.tolim.brainid.communal.event.persistence.OutboxEventEntity;
import cn.tolim.brainid.communal.event.persistence.OutboxEventMapper;
import cn.tolim.brainid.communal.event.persistence.WebhookDeliveryEntity;
import cn.tolim.brainid.communal.event.persistence.WebhookDeliveryMapper;
import cn.tolim.brainid.communal.event.persistence.WebhookSubscriptionMapper;
import cn.tolim.brainid.communal.event.repository.OutboxEventRepository;
import cn.tolim.brainid.communal.event.repository.WebhookDeliveryRepository;
import cn.tolim.brainid.communal.event.repository.WebhookSubscriptionRepository;
import cn.tolim.brainid.communal.event.service.EventPublisher;
import cn.tolim.brainid.communal.event.service.WebhookDispatcher;
import cn.tolim.brainid.communal.event.service.WebhookSubscriptionService;
import cn.tolim.brainid.communal.event.transport.WebhookTransport;
import cn.tolim.brainid.communal.test.db.TestPostgres;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.spring.MybatisSqlSessionFactoryBean;
import org.apache.ibatis.datasource.pooled.PooledDataSource;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import tools.jackson.databind.json.JsonMapper;

public abstract class EventPostgresTestSupport {

    protected static final long NODE_ID = 7;
    protected static final Instant NOW = Instant.parse("2026-05-01T09:00:00Z");
    protected static final Duration RETRY_DELAY = Duration.ofMinutes(1);
    protected static final int PAYLOAD_MAX_BYTES = 65_536;
    protected static final JsonMapper JSON_MAPPER = JsonMapper.builder().build();

    private static TestPostgres postgres;
    protected static PooledDataSource dataSource;
    private static SqlSessionFactory sqlSessionFactory;
    private static CryptoFacade crypto;

    protected MutableClock clock;
    protected SqlSession session;
    protected OutboxEventRepository outboxEvents;
    protected WebhookSubscriptionRepository subscriptions;
    protected WebhookDeliveryRepository deliveries;

    @BeforeAll
    static void startInfrastructure() throws Exception {
        if (postgres != null) {
            return;
        }
        // one container and one crypto facade per test JVM; the Testcontainers reaper stops the container
        postgres = new TestPostgres();
        postgres.migrate(Path.of(System.getProperty("brainid.db.dir")));
        crypto = CryptoFacade.create();
        dataSource = new PooledDataSource(
                "org.postgresql.Driver", postgres.jdbcUrl(), postgres.username(), postgres.password());
        sqlSessionFactory = buildSqlSessionFactory();
    }

    @BeforeEach
    void openSession() throws SQLException {
        clearTables();
        clock = MutableClock.at(NOW);
        session = sqlSessionFactory.openSession(true);
        outboxEvents = new MybatisOutboxEventRepository(session.getMapper(OutboxEventMapper.class));
        subscriptions =
                new MybatisWebhookSubscriptionRepository(session.getMapper(WebhookSubscriptionMapper.class));
        deliveries = new MybatisWebhookDeliveryRepository(session.getMapper(WebhookDeliveryMapper.class));
    }

    @AfterEach
    void closeSession() {
        session.close();
    }

    protected static CryptoFacade crypto() {
        return crypto;
    }

    protected EventPublisher eventPublisher() {
        return new EventPublisher(outboxEvents, subscriptions, deliveries, JSON_MAPPER, clock, PAYLOAD_MAX_BYTES);
    }

    protected WebhookSubscriptionService subscriptionService() {
        return new WebhookSubscriptionService(subscriptions, crypto.hmacSignatures(), clock);
    }

    protected WebhookDispatcher dispatcher(WebhookTransport transport) {
        return new WebhookDispatcher(
                deliveries,
                outboxEvents,
                subscriptions,
                transport,
                crypto.hmacSignatures(),
                JSON_MAPPER,
                RETRY_DELAY);
    }

    protected OutboxEvent appendPendingEvent(String eventType) {
        return outboxEvents.append(new DomainEvent(eventType, "account", "42", Map.of()), clock.instant());
    }

    protected WebhookSubscription registerSubscription(String url, String... eventTypes) {
        return subscriptions.create(url, "key-1", List.of(eventTypes), clock.instant());
    }

    protected OutboxEventEntity outboxEntity(long id) {
        return session.getMapper(OutboxEventMapper.class).selectById(id);
    }

    protected WebhookDeliveryEntity deliveryEntity(long id) {
        return session.getMapper(WebhookDeliveryMapper.class).selectById(id);
    }

    protected List<WebhookDeliveryEntity> deliveryEntitiesFor(long eventId) {
        return session.getMapper(WebhookDeliveryMapper.class)
                .selectList(Wrappers.<WebhookDeliveryEntity>lambdaQuery()
                        .eq(WebhookDeliveryEntity::getEventId, eventId)
                        .orderByAsc(WebhookDeliveryEntity::getId));
    }

    private static SqlSessionFactory buildSqlSessionFactory() throws Exception {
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
        factory.getConfiguration().addMapper(OutboxEventMapper.class);
        factory.getConfiguration().addMapper(WebhookSubscriptionMapper.class);
        factory.getConfiguration().addMapper(WebhookDeliveryMapper.class);
        return factory;
    }

    private static void clearTables() throws SQLException {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            statement.executeUpdate(
                    "truncate table brainid_webhook_deliveries, brainid_webhook_subscriptions, brainid_outbox_events");
        }
    }
}