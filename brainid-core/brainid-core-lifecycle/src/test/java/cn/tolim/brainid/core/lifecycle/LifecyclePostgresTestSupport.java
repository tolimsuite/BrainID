package cn.tolim.brainid.core.lifecycle;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.time.Instant;

import cn.tolim.brainid.core.authn.lockout.LockoutPolicy;
import cn.tolim.brainid.core.authn.lockout.LoginAttemptGuard;
import cn.tolim.brainid.core.authn.password.PasswordPolicy;
import cn.tolim.brainid.communal.core.id.SnowflakeIdGenerator;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.communal.data.config.AuditFieldHandler;
import cn.tolim.brainid.communal.data.config.SnowflakeIdentifierGenerator;
import cn.tolim.brainid.core.identity.domain.LoginName;
import cn.tolim.brainid.core.identity.persistence.AccountMapper;
import cn.tolim.brainid.core.identity.persistence.IdentityBindingMapper;
import cn.tolim.brainid.core.identity.persistence.MybatisLocalIdentityRepository;
import cn.tolim.brainid.core.identity.persistence.PasswordCredentialMapper;
import cn.tolim.brainid.core.identity.repository.LocalIdentityRepository;
import cn.tolim.brainid.core.lifecycle.domain.PasswordLifecyclePolicy;
import cn.tolim.brainid.core.lifecycle.persistence.AccountTokenMapper;
import cn.tolim.brainid.core.lifecycle.persistence.InvitationMapper;
import cn.tolim.brainid.core.lifecycle.persistence.MybatisAccountTokenRepository;
import cn.tolim.brainid.core.lifecycle.persistence.MybatisInvitationRepository;
import cn.tolim.brainid.core.lifecycle.persistence.MybatisPasswordHistoryRepository;
import cn.tolim.brainid.core.lifecycle.persistence.PasswordHistoryMapper;
import cn.tolim.brainid.core.lifecycle.repository.AccountTokenRepository;
import cn.tolim.brainid.core.lifecycle.repository.InvitationRepository;
import cn.tolim.brainid.core.lifecycle.repository.PasswordHistoryRepository;
import cn.tolim.brainid.core.lifecycle.service.AccountLifecycleService;
import cn.tolim.brainid.communal.test.cache.InMemoryCache;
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

public abstract class LifecyclePostgresTestSupport {

    protected static final long NODE_ID = 7;
    protected static final String PASSWORD = "correct horse battery staple";
    protected static final String NEW_PASSWORD = "new correct horse battery";
    protected static final Duration TTL = Duration.ofHours(1);
    protected static final int MIN_LENGTH = 12;
    protected static final int MAX_LENGTH = 128;
    protected static final int HISTORY_LENGTH = 3;
    protected static final PasswordLifecyclePolicy POLICY =
            new PasswordLifecyclePolicy(Duration.ofDays(90), HISTORY_LENGTH);

    private static TestPostgres postgres;
    private static CryptoFacade crypto;
    protected static PooledDataSource dataSource;
    private static SqlSessionFactory sqlSessionFactory;

    protected MutableClock clock;
    protected SqlSession session;
    protected LocalIdentityRepository identities;
    protected InvitationRepository invitations;
    protected AccountTokenRepository accountTokens;
    protected PasswordHistoryRepository passwordHistory;
    protected LoginAttemptGuard loginAttemptGuard;
    protected AccountLifecycleService service;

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
    void openSessionAndService() throws Exception {
        clearTables();
        clock = MutableClock.at(Instant.parse("2026-03-01T10:00:00Z"));
        session = sqlSessionFactory.openSession(true);
        identities = new MybatisLocalIdentityRepository(
                session.getMapper(AccountMapper.class),
                session.getMapper(PasswordCredentialMapper.class),
                session.getMapper(IdentityBindingMapper.class),
                new SnowflakeIdentifierGenerator(new SnowflakeIdGenerator(NODE_ID)));
        invitations = new MybatisInvitationRepository(session.getMapper(InvitationMapper.class));
        accountTokens = new MybatisAccountTokenRepository(session.getMapper(AccountTokenMapper.class));
        passwordHistory = new MybatisPasswordHistoryRepository(session.getMapper(PasswordHistoryMapper.class));
        loginAttemptGuard = new LoginAttemptGuard(
                new InMemoryCache(), new LockoutPolicy(3, Duration.ofMinutes(15)));
        service = new AccountLifecycleService(
                identities,
                invitations,
                accountTokens,
                passwordHistory,
                new PasswordPolicy(MIN_LENGTH, MAX_LENGTH),
                crypto.passwordHasher(),
                crypto.randomTokens(),
                crypto.digests(),
                loginAttemptGuard,
                POLICY,
                clock);
    }

    @AfterEach
    void closeSession() {
        session.close();
    }

    protected static CryptoFacade crypto() {
        return crypto;
    }

    protected long createAccount(String loginName) {
        return identities.createAccount(LoginName.of(loginName), loginName).id();
    }

    protected long createAccountWithPassword(String loginName, String password) {
        long accountId = createAccount(loginName);
        identities.setPasswordCredential(accountId, crypto.passwordHasher().hash(password));
        return accountId;
    }

    protected String tokenHash(String rawToken) {
        return crypto.digests().sha256Hex(rawToken);
    }

    protected boolean passwordMatches(long accountId, String password) {
        return identities.findPasswordCredential(accountId)
                .map(credential -> crypto.passwordHasher().matches(password, credential.secretHash()))
                .orElse(false);
    }

    protected int countInvitationRowsWithTokenHash(String tokenHash) {
        return countRowsWithTokenHash("brainid_account_invitations", tokenHash);
    }

    protected int countAccountTokenRowsWithTokenHash(String tokenHash) {
        return countRowsWithTokenHash("brainid_account_tokens", tokenHash);
    }

    private static int countRowsWithTokenHash(String table, String tokenHash) {
        String sql = "select count(*) from " + table + " where token_hash = ?";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, tokenHash);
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
        factory.getConfiguration().addMapper(AccountMapper.class);
        factory.getConfiguration().addMapper(PasswordCredentialMapper.class);
        factory.getConfiguration().addMapper(IdentityBindingMapper.class);
        factory.getConfiguration().addMapper(InvitationMapper.class);
        factory.getConfiguration().addMapper(AccountTokenMapper.class);
        factory.getConfiguration().addMapper(PasswordHistoryMapper.class);
        return factory;
    }

    private static void clearTables() throws Exception {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            statement.executeUpdate("truncate table "
                    + "brainid_password_history, brainid_account_tokens, brainid_account_invitations, "
                    + "brainid_identity_bindings, brainid_account_credentials, brainid_accounts cascade");
        }
    }
}