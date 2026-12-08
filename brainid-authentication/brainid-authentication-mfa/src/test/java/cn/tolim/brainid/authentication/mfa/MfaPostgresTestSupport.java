package cn.tolim.brainid.authentication.mfa;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import cn.tolim.brainid.communal.core.id.SnowflakeIdGenerator;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.communal.data.config.AuditFieldHandler;
import cn.tolim.brainid.communal.data.config.SnowflakeIdentifierGenerator;
import cn.tolim.brainid.authentication.mfa.credential.MfaCredentialRepository;
import cn.tolim.brainid.authentication.mfa.persistence.MfaCredentialMapper;
import cn.tolim.brainid.authentication.mfa.persistence.MybatisMfaCredentialRepository;
import cn.tolim.brainid.authentication.mfa.persistence.MybatisRecoveryCodeRepository;
import cn.tolim.brainid.authentication.mfa.persistence.RecoveryCodeMapper;
import cn.tolim.brainid.authentication.mfa.repository.RecoveryCodeRepository;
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

public abstract class MfaPostgresTestSupport {

    protected static final long NODE_ID = 7;
    protected static final Instant NOW = Instant.parse("2026-05-01T09:00:00Z");

    private static final SnowflakeIdGenerator ACCOUNT_IDS = new SnowflakeIdGenerator(NODE_ID);

    private static TestPostgres postgres;
    private static CryptoFacade crypto;
    protected static PooledDataSource dataSource;
    private static SqlSessionFactory sqlSessionFactory;

    protected SqlSession session;
    protected RecoveryCodeRepository recoveryCodes;
    protected MfaCredentialRepository mfaCredentials;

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
        session = sqlSessionFactory.openSession(true);
        recoveryCodes = new MybatisRecoveryCodeRepository(session.getMapper(RecoveryCodeMapper.class));
        mfaCredentials = new MybatisMfaCredentialRepository(session.getMapper(MfaCredentialMapper.class));
    }

    @AfterEach
    void closeSession() {
        session.close();
    }

    protected static CryptoFacade crypto() {
        return crypto;
    }

    protected static long createAccount(String loginName) {
        long accountId = ACCOUNT_IDS.nextId();
        Timestamp now = Timestamp.from(Instant.now());
        String sql = """
                insert into brainid_accounts
                       (id, login_name, display_name, status, version, created_at, updated_at)
                values (?, ?, ?, 'active', 0, ?, ?)
                """;
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, accountId);
            statement.setString(2, loginName);
            statement.setString(3, loginName);
            statement.setTimestamp(4, now);
            statement.setTimestamp(5, now);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("cannot insert account " + loginName, e);
        }
        return accountId;
    }

    protected static List<String> storedCodeHashes() {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(
                     "select code_hash from brainid_mfa_recovery_codes order by id")) {
            List<String> hashes = new ArrayList<>();
            while (resultSet.next()) {
                hashes.add(resultSet.getString(1));
            }
            return List.copyOf(hashes);
        } catch (SQLException e) {
            throw new IllegalStateException("cannot read stored recovery code hashes", e);
        }
    }

    protected static int countRecoveryCodeRows() {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(
                     "select count(*) from brainid_mfa_recovery_codes")) {
            resultSet.next();
            return resultSet.getInt(1);
        } catch (SQLException e) {
            throw new IllegalStateException("cannot count recovery code rows", e);
        }
    }

    protected static int countCredentialRows() {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(
                     "select count(*) from brainid_mfa_credentials")) {
            resultSet.next();
            return resultSet.getInt(1);
        } catch (SQLException e) {
            throw new IllegalStateException("cannot count mfa credential rows", e);
        }
    }

    protected static List<String> storedCredentialTexts() {
        String sql = """
                select concat_ws('|',
                               factor_type,
                               name,
                               coalesce(secret_key_id, ''),
                               coalesce(credential_id, ''),
                               coalesce(credential_json::text, ''))
                  from brainid_mfa_credentials
                 order by id
                """;
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(sql)) {
            List<String> texts = new ArrayList<>();
            while (resultSet.next()) {
                texts.add(resultSet.getString(1));
            }
            return List.copyOf(texts);
        } catch (SQLException e) {
            throw new IllegalStateException("cannot read stored mfa credential rows", e);
        }
    }

    protected static Optional<Instant> usedAt(String codeHash) {
        String sql = "select used_at from brainid_mfa_recovery_codes where code_hash = ?";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, codeHash);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return Optional.empty();
                }
                OffsetDateTime value = resultSet.getObject(1, OffsetDateTime.class);
                return Optional.ofNullable(value).map(OffsetDateTime::toInstant);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("cannot read used_at for a recovery code hash", e);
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
        factory.getConfiguration().addMapper(RecoveryCodeMapper.class);
        factory.getConfiguration().addMapper(MfaCredentialMapper.class);
        return factory;
    }

    private static void clearTables() throws SQLException {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            statement.executeUpdate(
                    "truncate table brainid_mfa_credentials, brainid_mfa_recovery_codes, brainid_accounts cascade");
        }
    }
}