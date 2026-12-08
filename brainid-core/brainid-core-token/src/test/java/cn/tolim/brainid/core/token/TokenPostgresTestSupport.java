package cn.tolim.brainid.core.token;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;

import cn.tolim.brainid.communal.core.id.SnowflakeIdGenerator;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.communal.data.config.AuditFieldHandler;
import cn.tolim.brainid.communal.data.config.SnowflakeIdentifierGenerator;
import cn.tolim.brainid.communal.test.db.TestPostgres;
import cn.tolim.brainid.core.token.persistence.MybatisPersonalAccessTokenRepository;
import cn.tolim.brainid.core.token.persistence.MybatisRefreshTokenRepository;
import cn.tolim.brainid.core.token.persistence.PersonalAccessTokenMapper;
import cn.tolim.brainid.core.token.persistence.RefreshTokenMapper;
import cn.tolim.brainid.core.token.repository.PersonalAccessTokenRepository;
import cn.tolim.brainid.core.token.repository.RefreshTokenRepository;
import cn.tolim.brainid.core.token.service.PersonalAccessTokenService;
import cn.tolim.brainid.core.token.service.RefreshTokenService;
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

public abstract class TokenPostgresTestSupport {

    protected static final long NODE_ID = 7;
    protected static final Instant NOW = Instant.parse("2026-04-01T09:00:00Z");

    private static TestPostgres postgres;
    private static CryptoFacade crypto;
    protected static PooledDataSource dataSource;
    private static SqlSessionFactory sqlSessionFactory;

    protected MutableClock clock;
    protected SqlSession session;
    protected RefreshTokenRepository refreshTokens;
    protected PersonalAccessTokenRepository personalAccessTokens;
    protected RefreshTokenService refreshTokenService;
    protected PersonalAccessTokenService personalAccessTokenService;
    private long nextAccountId = 1_000;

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
    void openSessionAndServices() throws Exception {
        clearTables();
        clock = MutableClock.at(NOW);
        session = sqlSessionFactory.openSession(true);
        refreshTokens = new MybatisRefreshTokenRepository(session.getMapper(RefreshTokenMapper.class));
        personalAccessTokens = new MybatisPersonalAccessTokenRepository(
                session.getMapper(PersonalAccessTokenMapper.class));
        refreshTokenService = new RefreshTokenService(refreshTokens, crypto, clock);
        personalAccessTokenService = new PersonalAccessTokenService(personalAccessTokens, crypto, clock);
    }

    @AfterEach
    void closeSession() {
        session.close();
    }

    protected static CryptoFacade crypto() {
        return crypto;
    }

    protected String tokenHash(String rawToken) {
        return crypto.digests().sha256Hex(rawToken);
    }

    protected long createAccount(String loginName) {
        long accountId = nextAccountId++;
        String sql = "insert into brainid_accounts (id, login_name, display_name, status, version, created_at, updated_at) "
                + "values (?, ?, ?, 'active', 0, now(), now())";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, accountId);
            statement.setString(2, loginName);
            statement.setString(3, loginName);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("cannot create account " + loginName, e);
        }
        return accountId;
    }

    protected int countRowsWithTokenHash(String table, String value) {
        String sql = "select count(*) from " + table + " where token_hash = ?";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, value);
            try (ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                return resultSet.getInt(1);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("cannot count rows in " + table, e);
        }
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
        factory.getConfiguration().addMapper(RefreshTokenMapper.class);
        factory.getConfiguration().addMapper(PersonalAccessTokenMapper.class);
        return factory;
    }

    private static void clearTables() throws Exception {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            statement.executeUpdate("truncate table brainid_refresh_tokens, brainid_personal_access_tokens");
            statement.executeUpdate("delete from brainid_accounts");
        }
    }
}