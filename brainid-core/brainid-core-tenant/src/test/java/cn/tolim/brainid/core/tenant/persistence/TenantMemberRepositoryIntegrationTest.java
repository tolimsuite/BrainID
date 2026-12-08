package cn.tolim.brainid.core.tenant.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.temporal.ChronoUnit;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.id.SnowflakeIdGenerator;
import cn.tolim.brainid.communal.data.config.AuditFieldHandler;
import cn.tolim.brainid.communal.data.config.SnowflakeIdentifierGenerator;
import cn.tolim.brainid.core.tenant.domain.Tenant;
import cn.tolim.brainid.core.tenant.domain.TenantCode;
import cn.tolim.brainid.core.tenant.domain.TenantMember;
import cn.tolim.brainid.core.tenant.domain.TenantMemberStatus;
import cn.tolim.brainid.core.tenant.error.TenantErrorCodes;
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

class TenantMemberRepositoryIntegrationTest {

    private static final long NODE_ID = 7;
    private static final long ALICE = 1001L;
    private static final long BOB = 1002L;
    private static final long CAROL = 1003L;
    private static final TestPostgres POSTGRES = new TestPostgres();

    private static PooledDataSource dataSource;
    private static SqlSessionFactory sqlSessionFactory;

    private SqlSession session;
    private MybatisTenantRepository tenantRepository;
    private MybatisTenantMemberRepository repository;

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
        tenantRepository = new MybatisTenantRepository(session.getMapper(TenantMapper.class));
        repository = new MybatisTenantMemberRepository(
                session.getMapper(TenantMapper.class),
                session.getMapper(TenantMemberMapper.class));
    }

    @AfterEach
    void tearDown() {
        session.close();
    }

    @Test
    void addsActiveMembershipAndFindsIt() throws Exception {
        long tenantId = createTenant("acme");
        insertAccount(ALICE, "alice");

        TenantMember member = repository.add(tenantId, ALICE);

        assertThat(member.id()).isPositive();
        assertThat(member.tenantId()).isEqualTo(tenantId);
        assertThat(member.accountId()).isEqualTo(ALICE);
        assertThat(member.status()).isEqualTo(TenantMemberStatus.ACTIVE);
        assertThat(member.version()).isZero();
        assertThat(member.createdAt()).isNotNull();
        assertThat(member.updatedAt()).isEqualTo(member.createdAt());

        TenantMember found = repository.findByTenantAndAccount(tenantId, ALICE).orElseThrow();
        assertThat(found.id()).isEqualTo(member.id());
        assertThat(found.status()).isEqualTo(TenantMemberStatus.ACTIVE);
        assertThat(found.createdAt()).isEqualTo(member.createdAt().truncatedTo(ChronoUnit.MICROS));
        assertThat(found.updatedAt()).isEqualTo(member.updatedAt().truncatedTo(ChronoUnit.MICROS));
    }

    @Test
    void rejectsDuplicateMembership() throws Exception {
        long tenantId = createTenant("acme");
        insertAccount(ALICE, "alice");
        repository.add(tenantId, ALICE);

        assertThatExceptionOfType(ConflictException.class)
                .isThrownBy(() -> repository.add(tenantId, ALICE))
                .withMessage("account " + ALICE + " is already a member of tenant " + tenantId)
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(TenantErrorCodes.TENANT_MEMBER_EXISTS));
    }

    @Test
    void allowsSameAccountInDifferentTenants() throws Exception {
        long acme = createTenant("acme");
        long globex = createTenant("globex");
        insertAccount(ALICE, "alice");

        repository.add(acme, ALICE);
        repository.add(globex, ALICE);

        assertThat(repository.listByTenant(acme)).extracting(TenantMember::accountId).containsExactly(ALICE);
        assertThat(repository.listByTenant(globex)).extracting(TenantMember::accountId).containsExactly(ALICE);
    }

    @Test
    void listsMembersOfTenantOnly() throws Exception {
        long acme = createTenant("acme");
        long globex = createTenant("globex");
        insertAccount(ALICE, "alice");
        insertAccount(BOB, "bob");
        insertAccount(CAROL, "carol");
        TenantMember first = repository.add(acme, ALICE);
        repository.add(globex, CAROL);
        TenantMember second = repository.add(acme, BOB);

        assertThat(repository.listByTenant(acme))
                .extracting(TenantMember::id)
                .containsExactly(first.id(), second.id());
        assertThat(repository.listByTenant(globex))
                .extracting(TenantMember::accountId)
                .containsExactly(CAROL);
        assertThat(repository.listByTenant(999_999L)).isEmpty();
        assertThat(repository.findByTenantAndAccount(acme, CAROL)).isEmpty();
    }

    @Test
    void listsMembershipsOfAccount() throws Exception {
        long acme = createTenant("acme");
        long globex = createTenant("globex");
        long initech = createTenant("initech");
        insertAccount(ALICE, "alice");
        insertAccount(BOB, "bob");
        repository.add(acme, ALICE);
        repository.add(globex, ALICE);
        repository.add(acme, BOB);

        assertThat(repository.listByAccount(ALICE)).extracting(TenantMember::tenantId)
                .containsExactly(acme, globex);
        assertThat(repository.listByAccount(BOB)).extracting(TenantMember::tenantId)
                .containsExactly(acme);
        assertThat(repository.listByAccount(999_999L)).isEmpty();
        assertThat(repository.listByAccount(ALICE)).extracting(TenantMember::tenantId)
                .doesNotContain(initech);
    }

    @Test
    void disablesAndEnablesMember() throws Exception {
        long tenantId = createTenant("acme");
        insertAccount(ALICE, "alice");
        TenantMember member = repository.add(tenantId, ALICE);

        TenantMember disabled = repository.updateStatus(tenantId, ALICE, TenantMemberStatus.DISABLED);

        assertThat(disabled.status()).isEqualTo(TenantMemberStatus.DISABLED);
        assertThat(disabled.version()).isEqualTo(1);
        assertThat(disabled.updatedAt()).isAfterOrEqualTo(member.updatedAt());
        assertThat(repository.findByTenantAndAccount(tenantId, ALICE).orElseThrow().status())
                .isEqualTo(TenantMemberStatus.DISABLED);

        TenantMember enabled = repository.updateStatus(tenantId, ALICE, TenantMemberStatus.ACTIVE);

        assertThat(enabled.status()).isEqualTo(TenantMemberStatus.ACTIVE);
        assertThat(enabled.version()).isEqualTo(2);
    }

    @Test
    void rejectsStatusUpdateForUnknownMember() {
        assertThatExceptionOfType(NotFoundException.class)
                .isThrownBy(() -> repository.updateStatus(999_999L, ALICE, TenantMemberStatus.DISABLED))
                .withMessage("tenant member not found for tenant 999999 and account " + ALICE)
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(TenantErrorCodes.TENANT_MEMBER_NOT_FOUND));
    }

    @Test
    void rejectsMembershipForUnknownTenant() throws Exception {
        insertAccount(ALICE, "alice");

        assertThatExceptionOfType(NotFoundException.class)
                .isThrownBy(() -> repository.add(999_999L, ALICE))
                .withMessage("tenant not found: 999999")
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(TenantErrorCodes.TENANT_NOT_FOUND));
    }

    @Test
    void rejectsMembershipForUnknownAccount() throws Exception {
        long tenantId = createTenant("acme");

        assertThatExceptionOfType(NotFoundException.class)
                .isThrownBy(() -> repository.add(tenantId, 999_999L))
                .withMessage("account not found: 999999")
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(TenantErrorCodes.TENANT_MEMBER_ACCOUNT_NOT_FOUND));
    }

    private long createTenant(String code) {
        Tenant tenant = tenantRepository.create(TenantCode.of(code), code.toUpperCase());
        return tenant.id();
    }

    private static void insertAccount(long accountId, String loginName) throws Exception {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "insert into brainid_accounts (id, login_name, status, version, created_at, updated_at)"
                             + " values (?, ?, 'active', 0, now(), now())")) {
            statement.setLong(1, accountId);
            statement.setString(2, loginName);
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
        factory.getConfiguration().addMapper(TenantMapper.class);
        factory.getConfiguration().addMapper(TenantMemberMapper.class);
        return factory;
    }

    private static void clearTables() throws Exception {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            statement.executeUpdate(
                    "truncate table brainid_tenant_members, brainid_org_units, brainid_tenants, brainid_accounts cascade");
        }
    }
}