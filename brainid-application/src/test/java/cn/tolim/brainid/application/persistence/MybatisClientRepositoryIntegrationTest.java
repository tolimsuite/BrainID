package cn.tolim.brainid.application.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.temporal.ChronoUnit;
import java.util.List;

import cn.tolim.brainid.application.domain.Client;
import cn.tolim.brainid.application.domain.ClientConsent;
import cn.tolim.brainid.application.domain.ClientStatus;
import cn.tolim.brainid.application.error.ClientErrorCodes;
import cn.tolim.brainid.application.repository.NewClient;
import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.id.SnowflakeIdGenerator;
import cn.tolim.brainid.communal.data.config.AuditFieldHandler;
import cn.tolim.brainid.communal.data.config.SnowflakeIdentifierGenerator;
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
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class MybatisClientRepositoryIntegrationTest {

    private static final long NODE_ID = 7;
    private static final String SECRET_HASH = "argon2id$synthetic-secret-hash";
    private static final TestPostgres POSTGRES = new TestPostgres();

    private static PooledDataSource dataSource;
    private static SqlSessionFactory sqlSessionFactory;

    private SqlSession session;
    private MybatisClientRepository repository;

    @BeforeAll
    static void startDatabase() throws Exception {
        POSTGRES.migrate(Path.of(System.getProperty("brainid.db.dir")));
        dataSource = new PooledDataSource(
                "org.postgresql.Driver",
                POSTGRES.jdbcUrl(),
                POSTGRES.username(),
                POSTGRES.password());
        sqlSessionFactory = buildSqlSessionFactory();
    }

    @AfterAll
    static void stopDatabase() {
        POSTGRES.close();
    }

    @BeforeEach
    void setUp() throws Exception {
        clearTables();
        session = sqlSessionFactory.openSession(true);
        repository = new MybatisClientRepository(
                session.getMapper(ClientMapper.class),
                session.getMapper(ConsentMapper.class));
    }

    @AfterEach
    void tearDown() {
        session.close();
    }

    @Test
    void createsClientAndFindsItByIdAndClientId() {
        Client created = repository.create(newClient("reporting-portal"));

        assertThat(created.id()).isPositive();
        assertThat(created.clientId()).isEqualTo("reporting-portal");
        assertThat(created.clientSecretHash()).isEqualTo(SECRET_HASH);
        assertThat(created.name()).isEqualTo("Reporting Portal");
        assertThat(created.redirectUris()).containsExactly(
                "https://portal.example.com/callback", "https://portal.example.com/silent");
        assertThat(created.grantTypes()).containsExactly("authorization_code", "refresh_token");
        assertThat(created.scopes()).containsExactly("openid", "reports.read");
        assertThat(created.accessPaths()).containsExactly("/api/reports", "/api/exports");
        assertThat(created.ipWhitelist()).containsExactly("10.0.0.0/8");
        assertThat(created.accessTokenTtlSeconds()).isEqualTo(900);
        assertThat(created.refreshTokenTtlSeconds()).isEqualTo(86_400);
        assertThat(created.status()).isEqualTo(ClientStatus.ACTIVE);
        assertThat(created.createdAt()).isNotNull();
        assertThat(created.updatedAt()).isEqualTo(created.createdAt());
        assertThat(created.version()).isZero();

        Client loadedById = repository.findById(created.id()).orElseThrow();
        Client loadedByClientId = repository.findByClientId("reporting-portal").orElseThrow();

        assertThat(loadedById.id()).isEqualTo(created.id());
        assertThat(loadedById.clientSecretHash()).isEqualTo(SECRET_HASH);
        assertThat(loadedById.redirectUris()).containsExactlyElementsOf(created.redirectUris());
        assertThat(loadedById.grantTypes()).containsExactlyElementsOf(created.grantTypes());
        assertThat(loadedById.scopes()).containsExactlyElementsOf(created.scopes());
        assertThat(loadedById.accessPaths()).containsExactlyElementsOf(created.accessPaths());
        assertThat(loadedById.ipWhitelist()).containsExactlyElementsOf(created.ipWhitelist());
        assertThat(loadedById.refreshTokenTtlSeconds()).isEqualTo(86_400);
        assertThat(loadedById.createdAt()).isEqualTo(created.createdAt().truncatedTo(ChronoUnit.MICROS));
        assertThat(loadedById.updatedAt()).isEqualTo(created.updatedAt().truncatedTo(ChronoUnit.MICROS));
        assertThat(loadedById.version()).isZero();
        assertThat(loadedByClientId.id()).isEqualTo(created.id());
        assertThat(loadedByClientId.clientId()).isEqualTo("reporting-portal");
    }

    @Test
    void storesEmptyListsAndNullRefreshTtlWhenOptionalAttributesAreAbsent() {
        NewClient draft = new NewClient(
                "bare-client",
                SECRET_HASH,
                "Bare",
                List.of("https://bare.example.com/callback"),
                List.of("client_credentials"),
                List.of("reports.read"),
                null,
                null,
                300,
                null);

        Client created = repository.create(draft);
        Client loaded = repository.findById(created.id()).orElseThrow();

        assertThat(loaded.accessPaths()).isEmpty();
        assertThat(loaded.ipWhitelist()).isEmpty();
        assertThat(loaded.refreshTokenTtlSeconds()).isNull();
        assertThat(loaded.accessTokenTtlSeconds()).isEqualTo(300);
    }

    @Test
    void returnsEmptyForUnknownClient() {
        assertThat(repository.findById(999_999L)).isEmpty();
        assertThat(repository.findByClientId("missing-client")).isEmpty();
        assertThat(repository.findConsent(999_999L, "subject-1")).isEmpty();
    }

    @Test
    void findsOnlyActiveClients() throws Exception {
        Client active = repository.create(newClient("active-client"));
        repository.create(newClient("disabled-client"));
        disableClient("disabled-client");

        List<Client> activeClients = repository.findActive();

        assertThat(activeClients).extracting(Client::id).containsExactly(active.id());
    }

    @Test
    void rejectsDuplicateClientId() {
        repository.create(newClient("reporting-portal"));

        assertThatExceptionOfType(ConflictException.class)
                .isThrownBy(() -> repository.create(newClient("reporting-portal")))
                .withMessage("client id is already taken")
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(ClientErrorCodes.CLIENT_ID_TAKEN));
    }

    @Test
    void grantsConsentAndFindsIt() {
        Client client = repository.create(newClient("consent-client"));

        ClientConsent granted = repository.grantConsent(
                client.id(), "subject-1", List.of("openid", "reports.read"));

        assertThat(granted.id()).isPositive();
        assertThat(granted.clientId()).isEqualTo(client.id());
        assertThat(granted.subjectId()).isEqualTo("subject-1");
        assertThat(granted.scopes()).containsExactly("openid", "reports.read");
        assertThat(granted.grantedAt()).isNotNull();
        assertThat(granted.version()).isZero();

        ClientConsent found = repository.findConsent(client.id(), "subject-1").orElseThrow();
        assertThat(found.id()).isEqualTo(granted.id());
        assertThat(found.scopes()).containsExactly("openid", "reports.read");
        assertThat(found.grantedAt()).isEqualTo(granted.grantedAt().truncatedTo(ChronoUnit.MICROS));
    }

    @Test
    void regrantingConsentReplacesScopesOnTheSingleRow() {
        Client client = repository.create(newClient("consent-client"));
        ClientConsent first = repository.grantConsent(client.id(), "subject-1", List.of("openid"));

        ClientConsent second = repository.grantConsent(
                client.id(), "subject-1", List.of("openid", "reports.read"));

        assertThat(second.id()).isEqualTo(first.id());
        assertThat(second.scopes()).containsExactly("openid", "reports.read");
        assertThat(second.version()).isEqualTo(1);
        ClientConsent found = repository.findConsent(client.id(), "subject-1").orElseThrow();
        assertThat(found.id()).isEqualTo(first.id());
        assertThat(found.scopes()).containsExactly("openid", "reports.read");
        assertThat(found.version()).isEqualTo(1);
    }

    @Test
    void revokesConsent() {
        Client client = repository.create(newClient("consent-client"));
        repository.grantConsent(client.id(), "subject-1", List.of("openid"));

        repository.revokeConsent(client.id(), "subject-1");

        assertThat(repository.findConsent(client.id(), "subject-1")).isEmpty();
    }

    @Test
    void rejectsRevokingMissingConsent() {
        assertThatExceptionOfType(NotFoundException.class)
                .isThrownBy(() -> repository.revokeConsent(999_999L, "subject-1"))
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(ClientErrorCodes.CONSENT_NOT_FOUND));
    }

    @Test
    void rejectsConsentForUnknownClient() {
        assertThatExceptionOfType(NotFoundException.class)
                .isThrownBy(() -> repository.grantConsent(999_999L, "subject-1", List.of("openid")))
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(ClientErrorCodes.CLIENT_NOT_FOUND));
    }

    @Test
    void keepsConsentsIndependentPerSubject() {
        Client client = repository.create(newClient("consent-client"));
        repository.grantConsent(client.id(), "subject-1", List.of("openid"));
        repository.grantConsent(client.id(), "subject-2", List.of("profile"));

        repository.revokeConsent(client.id(), "subject-1");

        assertThat(repository.findConsent(client.id(), "subject-1")).isEmpty();
        assertThat(repository.findConsent(client.id(), "subject-2").orElseThrow().scopes())
                .containsExactly("profile");
    }

    private static NewClient newClient(String clientId) {
        return new NewClient(
                clientId,
                SECRET_HASH,
                "Reporting Portal",
                List.of("https://portal.example.com/callback", "https://portal.example.com/silent"),
                List.of("authorization_code", "refresh_token"),
                List.of("openid", "reports.read"),
                List.of("/api/reports", "/api/exports"),
                List.of("10.0.0.0/8"),
                900,
                86_400);
    }

    private static void disableClient(String clientId) throws Exception {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "update brainid_clients set status = 'disabled' where client_id = ?")) {
            statement.setString(1, clientId);
            statement.executeUpdate();
        }
    }

    private static SqlSessionFactory buildSqlSessionFactory() throws Exception {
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
        factory.getConfiguration().addMapper(ClientMapper.class);
        factory.getConfiguration().addMapper(ConsentMapper.class);
        return factory;
    }

    private static void clearTables() throws Exception {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            statement.executeUpdate("truncate table brainid_application_organizations,"
                    + " brainid_application_users, brainid_application_groups, brainid_application_links,"
                    + " brainid_client_consents, brainid_protocol_client_configs, brainid_clients");
        }
    }
}