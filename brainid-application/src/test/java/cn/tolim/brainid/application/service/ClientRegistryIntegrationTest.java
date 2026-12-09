package cn.tolim.brainid.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.List;

import cn.tolim.brainid.application.domain.Client;
import cn.tolim.brainid.application.domain.ClientConsent;
import cn.tolim.brainid.application.domain.ClientStatus;
import cn.tolim.brainid.application.domain.RegisteredClient;
import cn.tolim.brainid.application.error.ClientErrorCodes;
import cn.tolim.brainid.application.persistence.ClientMapper;
import cn.tolim.brainid.application.persistence.ConsentMapper;
import cn.tolim.brainid.application.persistence.MybatisClientRepository;
import cn.tolim.brainid.application.repository.ClientRepository;
import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.id.SnowflakeIdGenerator;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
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

class ClientRegistryIntegrationTest {

    private static final long NODE_ID = 7;
    private static final TestPostgres POSTGRES = new TestPostgres();
    private static final CryptoFacade CRYPTO = CryptoFacade.create();

    private static PooledDataSource dataSource;
    private static SqlSessionFactory sqlSessionFactory;

    private SqlSession session;
    private ClientRepository repository;
    private ClientRegistry registry;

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
        CRYPTO.close();
        POSTGRES.close();
    }

    @BeforeEach
    void setUp() throws Exception {
        clearTables();
        session = sqlSessionFactory.openSession(true);
        repository = new MybatisClientRepository(
                session.getMapper(ClientMapper.class),
                session.getMapper(ConsentMapper.class));
        registry = new ClientRegistry(repository, CRYPTO);
    }

    @AfterEach
    void tearDown() {
        session.close();
    }

    @Test
    void registersClientAndPersistsOnlyTheSecretHash() {
        RegisteredClient registered = registry.register(registration("reports-client"));

        Client client = registered.client();
        assertThat(registered.rawSecret())
                .hasSize(43)
                .matches("[A-Za-z0-9_-]+");
        assertThat(client.id()).isPositive();
        assertThat(client.clientId()).isEqualTo("reports-client");
        assertThat(client.status()).isEqualTo(ClientStatus.ACTIVE);
        assertThat(client.version()).isZero();
        assertThat(client.clientSecretHash())
                .startsWith("argon2id$")
                .isNotEqualTo(registered.rawSecret());
        assertThat(registered.toString()).doesNotContain(registered.rawSecret());

        Client persisted = repository.findByClientId("reports-client").orElseThrow();
        assertThat(persisted.clientSecretHash()).isEqualTo(client.clientSecretHash());
        assertThat(persisted.clientSecretHash()).isNotEqualTo(registered.rawSecret());
        assertThat(CRYPTO.passwordHasher().matches(registered.rawSecret(), persisted.clientSecretHash()))
                .isTrue();
        assertThat(persisted.redirectUris()).containsExactly("https://portal.example.com/callback");
        assertThat(registry.findByClientId("reports-client")).isPresent();
    }

    @Test
    void verifiesMatchingSecret() {
        RegisteredClient registered = registry.register(registration("reports-client"));

        assertThat(registry.verifySecret("reports-client", registered.rawSecret())).isTrue();
    }

    @Test
    void rejectsWrongSecret() {
        registry.register(registration("reports-client"));

        assertThat(registry.verifySecret("reports-client", "synthetic-wrong-secret")).isFalse();
    }

    @Test
    void rejectsSecretForUnknownClient() {
        assertThat(registry.verifySecret("missing-client", "synthetic-wrong-secret")).isFalse();
    }

    @Test
    void rejectsSecretWhenClientIsDisabled() throws Exception {
        RegisteredClient registered = registry.register(registration("reports-client"));
        disableClient("reports-client");

        assertThat(registry.verifySecret("reports-client", registered.rawSecret())).isFalse();
    }

    @Test
    void listsOnlyActiveClients() throws Exception {
        registry.register(registration("active-client"));
        registry.register(registration("disabled-client"));
        disableClient("disabled-client");

        assertThat(registry.findActiveClients())
                .extracting(Client::clientId)
                .containsExactly("active-client");
    }

    @Test
    void rejectsDuplicateClientId() {
        registry.register(registration("reports-client"));

        assertThatExceptionOfType(ConflictException.class)
                .isThrownBy(() -> registry.register(registration("reports-client")))
                .withMessage("client id is already taken")
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(ClientErrorCodes.CLIENT_ID_TAKEN));
    }

    @Test
    void rejectsClientIdOutsideThePattern() {
        assertThatExceptionOfType(IllegalArgumentException.class)
                .isThrownBy(() -> registry.register(registration("Reports-Client")))
                .withMessageContaining("clientId must match");
        assertThatExceptionOfType(IllegalArgumentException.class)
                .isThrownBy(() -> registry.register(registration("ab")))
                .withMessageContaining("clientId must match");
        assertThatExceptionOfType(IllegalArgumentException.class)
                .isThrownBy(() -> registry.register(registration("9lives")))
                .withMessageContaining("clientId must match");
    }

    @Test
    void rejectsRedirectUriThatIsNotHttpOrHttps() {
        ClientRegistration registration = registration(
                List.of("com.example.app:/callback"), List.of("authorization_code"), List.of("openid"));

        assertThatExceptionOfType(IllegalArgumentException.class)
                .isThrownBy(() -> registry.register(registration))
                .withMessageContaining("redirect URI must be absolute http(s) without fragment");
    }

    @Test
    void rejectsRelativeRedirectUri() {
        ClientRegistration registration = registration(
                List.of("/callback"), List.of("authorization_code"), List.of("openid"));

        assertThatExceptionOfType(IllegalArgumentException.class)
                .isThrownBy(() -> registry.register(registration))
                .withMessageContaining("redirect URI must be absolute http(s) without fragment");
    }

    @Test
    void rejectsRedirectUriWithFragment() {
        ClientRegistration registration = registration(
                List.of("https://portal.example.com/callback#fragment"),
                List.of("authorization_code"),
                List.of("openid"));

        assertThatExceptionOfType(IllegalArgumentException.class)
                .isThrownBy(() -> registry.register(registration))
                .withMessageContaining("redirect URI must be absolute http(s) without fragment");
    }

    @Test
    void rejectsEmptyGrantTypes() {
        ClientRegistration registration = registration(
                List.of("https://portal.example.com/callback"), List.of(), List.of("openid"));

        assertThatExceptionOfType(IllegalArgumentException.class)
                .isThrownBy(() -> registry.register(registration))
                .withMessage("grantTypes must not be empty");
    }

    @Test
    void rejectsBlankGrantType() {
        ClientRegistration registration = registration(
                List.of("https://portal.example.com/callback"), List.of(" "), List.of("openid"));

        assertThatExceptionOfType(IllegalArgumentException.class)
                .isThrownBy(() -> registry.register(registration))
                .withMessageContaining("grantTypes must not be blank");
    }

    @Test
    void rejectsEmptyScopes() {
        ClientRegistration registration = registration(
                List.of("https://portal.example.com/callback"), List.of("authorization_code"), List.of());

        assertThatExceptionOfType(IllegalArgumentException.class)
                .isThrownBy(() -> registry.register(registration))
                .withMessage("scopes must not be empty");
    }

    @Test
    void rejectsNonPositiveAccessTokenTtl() {
        ClientRegistration zeroTtl = registration(
                List.of("https://portal.example.com/callback"),
                List.of("authorization_code"),
                List.of("openid"),
                0,
                86_400);
        ClientRegistration negativeTtl = registration(
                List.of("https://portal.example.com/callback"),
                List.of("authorization_code"),
                List.of("openid"),
                -1,
                86_400);

        assertThatExceptionOfType(IllegalArgumentException.class)
                .isThrownBy(() -> registry.register(zeroTtl))
                .withMessage("accessTokenTtlSeconds must be positive but was 0");
        assertThatExceptionOfType(IllegalArgumentException.class)
                .isThrownBy(() -> registry.register(negativeTtl))
                .withMessage("accessTokenTtlSeconds must be positive but was -1");
    }

    @Test
    void rejectsNonPositiveRefreshTokenTtl() {
        ClientRegistration registration = registration(
                List.of("https://portal.example.com/callback"),
                List.of("authorization_code"),
                List.of("openid"),
                900,
                0);

        assertThatExceptionOfType(IllegalArgumentException.class)
                .isThrownBy(() -> registry.register(registration))
                .withMessage("refreshTokenTtlSeconds must be positive but was 0");
    }

    @Test
    void acceptsNullRefreshTokenTtl() {
        ClientRegistration registration = registration(
                List.of("https://portal.example.com/callback"),
                List.of("authorization_code"),
                List.of("openid"),
                900,
                null);

        RegisteredClient registered = registry.register(registration);

        assertThat(registered.client().refreshTokenTtlSeconds()).isNull();
        assertThat(repository.findById(registered.client().id()).orElseThrow().refreshTokenTtlSeconds())
                .isNull();
    }

    @Test
    void delegatesConsentLifecycle() {
        RegisteredClient registered = registry.register(registration("reports-client"));
        long clientId = registered.client().id();

        ClientConsent granted = registry.grantConsent(clientId, "subject-1", List.of("openid"));

        assertThat(granted.clientId()).isEqualTo(clientId);
        assertThat(granted.subjectId()).isEqualTo("subject-1");
        assertThat(granted.scopes()).containsExactly("openid");
        assertThat(registry.findConsent(clientId, "subject-1").orElseThrow().id())
                .isEqualTo(granted.id());

        registry.revokeConsent(clientId, "subject-1");

        assertThat(registry.findConsent(clientId, "subject-1")).isEmpty();
    }

    private static ClientRegistration registration(String clientId) {
        return new ClientRegistration(
                clientId,
                "Reporting Portal",
                List.of("https://portal.example.com/callback"),
                List.of("authorization_code", "refresh_token"),
                List.of("openid", "reports.read"),
                List.of("/api/reports"),
                List.of("10.0.0.0/8"),
                900,
                86_400);
    }

    private static ClientRegistration registration(
            List<String> redirectUris, List<String> grantTypes, List<String> scopes) {
        return registration(redirectUris, grantTypes, scopes, 900, 86_400);
    }

    private static ClientRegistration registration(
            List<String> redirectUris,
            List<String> grantTypes,
            List<String> scopes,
            int accessTokenTtlSeconds,
            Integer refreshTokenTtlSeconds) {
        return new ClientRegistration(
                "reports-client",
                "Reporting Portal",
                redirectUris,
                grantTypes,
                scopes,
                List.of(),
                List.of(),
                accessTokenTtlSeconds,
                refreshTokenTtlSeconds);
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