package cn.tolim.brainid.core.identity.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.time.temporal.ChronoUnit;
import java.util.List;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.id.SnowflakeIdGenerator;
import cn.tolim.brainid.communal.data.config.AuditFieldHandler;
import cn.tolim.brainid.communal.data.config.SnowflakeIdentifierGenerator;
import cn.tolim.brainid.core.identity.account.LocalAccountRef;
import cn.tolim.brainid.core.identity.external.ExternalIdentity;
import cn.tolim.brainid.core.identity.mapping.ExternalIdentityMapping;
import cn.tolim.brainid.core.identity.domain.Account;
import cn.tolim.brainid.core.identity.domain.AccountStatus;
import cn.tolim.brainid.core.identity.domain.IdentityBinding;
import cn.tolim.brainid.core.identity.domain.LoginName;
import cn.tolim.brainid.core.identity.domain.PasswordCredential;
import cn.tolim.brainid.core.identity.error.IdentityErrorCodes;
import cn.tolim.brainid.core.identity.repository.AccountPage;
import cn.tolim.brainid.core.identity.repository.AccountSearch;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.OptimisticLockerInnerInterceptor;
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

class LocalIdentityRepositoryIntegrationTest {

    private static final long NODE_ID = 7;
    private static final ExternalIdentity FEISHU_123 = new ExternalIdentity("feishu", "ou_123");
    private static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"));

    private static PooledDataSource dataSource;
    private static SqlSessionFactory sqlSessionFactory;

    private SqlSession session;
    private MybatisLocalIdentityRepository repository;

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
        clearTables();
        session = sqlSessionFactory.openSession(true);
        repository = new MybatisLocalIdentityRepository(
                session.getMapper(AccountMapper.class),
                session.getMapper(PasswordCredentialMapper.class),
                session.getMapper(IdentityBindingMapper.class),
                new SnowflakeIdentifierGenerator(new SnowflakeIdGenerator(NODE_ID)));
    }

    @AfterEach
    void tearDown() {
        session.close();
    }

    @Test
    void createsAccountWithGeneratedIdentityAndAuditFields() {
        Account account = repository.createAccount(LoginName.of(" Admin "), " Alice ");

        assertThat(account.id()).isPositive();
        assertThat(account.loginName()).isEqualTo("admin");
        assertThat(account.displayName()).isEqualTo("Alice");
        assertThat(account.status()).isEqualTo(AccountStatus.ACTIVE);
        assertThat(account.createdAt()).isNotNull();
        assertThat(account.updatedAt()).isEqualTo(account.createdAt());
        assertThat(account.version()).isZero();

        Account loaded = repository.findAccount(account.id()).orElseThrow();
        assertThat(loaded.loginName()).isEqualTo("admin");
        assertThat(loaded.displayName()).isEqualTo("Alice");
        assertThat(loaded.status()).isEqualTo(AccountStatus.ACTIVE);
        assertThat(loaded.createdAt()).isEqualTo(account.createdAt().truncatedTo(ChronoUnit.MICROS));
        assertThat(loaded.updatedAt()).isEqualTo(account.updatedAt().truncatedTo(ChronoUnit.MICROS));
        assertThat(repository.findAccountByLoginName(LoginName.of("ADMIN"))).isPresent();
    }

    @Test
    void rejectsDuplicateLoginNameIgnoringCase() {
        repository.createAccount(LoginName.of("admin"), "Alice");

        assertThatExceptionOfType(ConflictException.class)
                .isThrownBy(() -> repository.createAccount(LoginName.of("ADMIN"), "Other"))
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(IdentityErrorCodes.LOGIN_NAME_TAKEN));
    }

    @Test
    void storesAndReplacesPasswordCredential() {
        Account account = repository.createAccount(LoginName.of("admin"), "Alice");
        assertThat(repository.findPasswordCredential(account.id())).isEmpty();

        repository.setPasswordCredential(account.id(), "hash-1");
        PasswordCredential first = repository.findPasswordCredential(account.id()).orElseThrow();
        assertThat(first.secretHash()).isEqualTo("hash-1");
        assertThat(first.version()).isZero();

        repository.setPasswordCredential(account.id(), "hash-2");
        PasswordCredential second = repository.findPasswordCredential(account.id()).orElseThrow();
        assertThat(second.secretHash()).isEqualTo("hash-2");
        assertThat(second.version()).isEqualTo(1);
        assertThat(second.createdAt()).isEqualTo(first.createdAt());
    }

    @Test
    void bindsExternalIdentityAndFindsAccount() {
        Account account = repository.createAccount(LoginName.of("admin"), "Alice");

        IdentityBinding binding = repository.bindExternalIdentity(account.id(), FEISHU_123);

        assertThat(binding.id()).isPositive();
        assertThat(binding.accountId()).isEqualTo(account.id());
        assertThat(binding.identity().provider()).isEqualTo("feishu");
        assertThat(binding.identity().externalId()).isEqualTo("ou_123");
        assertThat(repository.findAccountByExternalIdentity(FEISHU_123).orElseThrow().id())
                .isEqualTo(account.id());
    }

    @Test
    void rejectsDuplicateExternalIdentity() {
        Account first = repository.createAccount(LoginName.of("first"), "First");
        Account second = repository.createAccount(LoginName.of("second"), "Second");
        repository.bindExternalIdentity(first.id(), FEISHU_123);

        assertThatExceptionOfType(ConflictException.class)
                .isThrownBy(() -> repository.bindExternalIdentity(second.id(), FEISHU_123))
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(IdentityErrorCodes.EXTERNAL_IDENTITY_TAKEN));
    }

    @Test
    void rejectsBindingToMissingAccount() {
        assertThatExceptionOfType(NotFoundException.class)
                .isThrownBy(() -> repository.bindExternalIdentity(999_999L, FEISHU_123))
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(IdentityErrorCodes.ACCOUNT_NOT_FOUND));
    }

    @Test
    void rejectsInvalidBindingInput() {
        Account account = repository.createAccount(LoginName.of("admin"), "Alice");

        assertThatNullPointerException()
                .isThrownBy(() -> repository.bindExternalIdentity(account.id(), null))
                .withMessage("identity must not be null");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> repository.setPasswordCredential(account.id(), " "))
                .withMessage("passwordHash must not be blank");
    }

    @Test
    void resolvesLinkedAccountThroughTheIdentityMappingCore() {
        Account account = repository.createAccount(LoginName.of("alice"), "Alice");
        repository.bindExternalIdentity(account.id(), FEISHU_123);
        ExternalIdentityMapping mapping = new ExternalIdentityMapping(new LocalAccountDirectoryAdapter(repository));

        LocalAccountRef linked = mapping.requireLinked(FEISHU_123);

        assertThat(linked.id()).isEqualTo(account.id());
        assertThat(linked.loginName()).isEqualTo("alice");
        assertThat(linked.displayName()).isEqualTo("Alice");
        assertThat(linked.enabled()).isTrue();
    }

    @Test
    void findsAccountsByIdsOrderedByLoginName() {
        Account alice = repository.createAccount(LoginName.of("alice"), "Alice");
        Account bob = repository.createAccount(LoginName.of("bob"), "Bob");
        repository.createAccount(LoginName.of("carol"), "Carol");

        List<Account> found = repository.findAccounts(List.of(bob.id(), alice.id()));

        assertThat(found).extracting(Account::loginName).containsExactly("alice", "bob");
        assertThat(repository.findAccounts(List.of())).isEmpty();
    }

    @Test
    void searchesAccountsWithFiltersAndPagination() {
        Account alice = repository.createAccount(LoginName.of("alice"), "Alice Smith");
        Account bob = repository.createAccount(LoginName.of("bob"), "Bob Jones");
        Account carol = repository.createAccount(LoginName.of("carol"), "Carol Smith");
        List<Long> accountIds = List.of(alice.id(), bob.id(), carol.id());

        AccountPage firstPage = repository.searchAccounts(AccountSearch.of(accountIds, 0, 2));
        AccountPage secondPage = repository.searchAccounts(AccountSearch.of(accountIds, 2, 2));

        assertThat(firstPage.total()).isEqualTo(3);
        assertThat(firstPage.accounts()).extracting(Account::loginName).containsExactly("alice", "bob");
        assertThat(secondPage.total()).isEqualTo(3);
        assertThat(secondPage.accounts()).extracting(Account::loginName).containsExactly("carol");
        AccountPage unrestricted = repository.searchAccounts(AccountSearch.of(List.of(), 0, 10));
        assertThat(unrestricted.total()).isEqualTo(3);
        assertThat(unrestricted.accounts()).extracting(Account::loginName).containsExactly("alice", "bob", "carol");
    }

    @Test
    void searchesAccountsByLoginNameDisplayNameAndStatus() {
        Account alice = repository.createAccount(LoginName.of("alice"), "Alice Smith");
        Account bob = repository.createAccount(LoginName.of("bob"), "Bob Jones");
        repository.updateStatus(bob.id(), AccountStatus.DISABLED);
        List<Long> accountIds = List.of(alice.id(), bob.id());

        AccountPage byLoginName = repository.searchAccounts(
                new AccountSearch(accountIds, "alice", null, null, null, 0, 10));
        AccountPage byDisplayName = repository.searchAccounts(
                new AccountSearch(accountIds, null, "ALICE SMITH", null, null, 0, 10));
        AccountPage byDisplayNameContains = repository.searchAccounts(
                new AccountSearch(accountIds, null, null, "jones", null, 0, 10));
        AccountPage byActive = repository.searchAccounts(
                new AccountSearch(accountIds, null, null, null, AccountStatus.ACTIVE, 0, 10));
        AccountPage byDisabled = repository.searchAccounts(
                new AccountSearch(accountIds, null, null, null, AccountStatus.DISABLED, 0, 10));

        assertThat(byLoginName.accounts()).extracting(Account::loginName).containsExactly("alice");
        assertThat(byDisplayName.accounts()).extracting(Account::loginName).containsExactly("alice");
        assertThat(byDisplayNameContains.accounts()).extracting(Account::loginName).containsExactly("bob");
        assertThat(byActive.accounts()).extracting(Account::loginName).containsExactly("alice");
        assertThat(byDisabled.accounts()).extracting(Account::loginName).containsExactly("bob");
    }

    @Test
    void updatesAndClearsDisplayName() {
        Account account = repository.createAccount(LoginName.of("alice"), "Alice");

        Account updated = repository.updateProfile(account.id(), " Alice Cooper ");
        Account cleared = repository.updateProfile(account.id(), "  ");

        assertThat(updated.displayName()).isEqualTo("Alice Cooper");
        assertThat(updated.version()).isEqualTo(1);
        assertThat(cleared.displayName()).isNull();
        assertThat(cleared.version()).isEqualTo(2);
        assertThat(repository.findAccount(account.id()).orElseThrow().displayName()).isNull();
    }

    @Test
    void updatesAccountStatus() {
        Account account = repository.createAccount(LoginName.of("alice"), "Alice");

        Account disabled = repository.updateStatus(account.id(), AccountStatus.DISABLED);

        assertThat(disabled.status()).isEqualTo(AccountStatus.DISABLED);
        assertThat(disabled.version()).isEqualTo(1);
        assertThat(repository.findAccount(account.id()).orElseThrow().status())
                .isEqualTo(AccountStatus.DISABLED);
    }

    @Test
    void rejectsProfileAndStatusUpdatesForUnknownAccount() {
        assertThatExceptionOfType(NotFoundException.class)
                .isThrownBy(() -> repository.updateProfile(999_999L, "Missing"))
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(IdentityErrorCodes.ACCOUNT_NOT_FOUND));
        assertThatExceptionOfType(NotFoundException.class)
                .isThrownBy(() -> repository.updateStatus(999_999L, AccountStatus.DISABLED))
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(IdentityErrorCodes.ACCOUNT_NOT_FOUND));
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
        factory.getConfiguration().addMapper(AccountMapper.class);
        factory.getConfiguration().addMapper(PasswordCredentialMapper.class);
        factory.getConfiguration().addMapper(IdentityBindingMapper.class);
        return factory;
    }

    private static void migrateSchema() throws Exception {
        Path dbDirectory = Path.of(System.getProperty("brainid.db.dir"));
        try (Connection connection = DriverManager.getConnection(
                POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
             DirectoryResourceAccessor accessor = new DirectoryResourceAccessor(dbDirectory)) {
            Database database = DatabaseFactory.getInstance()
                    .findCorrectDatabaseImplementation(new JdbcConnection(connection));
            try (Liquibase liquibase = new Liquibase("changelog.yaml", accessor, database)) {
                liquibase.update(new Contexts(), new LabelExpression());
            }
        }
    }

    private static void clearTables() throws Exception {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            statement.executeUpdate(
                    "truncate table brainid_identity_bindings, brainid_account_credentials, brainid_accounts cascade");
        }
    }
}