package cn.tolim.brainid.core.tenant.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.temporal.ChronoUnit;
import java.util.List;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.id.SnowflakeIdGenerator;
import cn.tolim.brainid.communal.data.config.AuditFieldHandler;
import cn.tolim.brainid.communal.data.config.SnowflakeIdentifierGenerator;
import cn.tolim.brainid.core.tenant.domain.OrgUnit;
import cn.tolim.brainid.core.tenant.domain.OrgUnitMember;
import cn.tolim.brainid.core.tenant.domain.Tenant;
import cn.tolim.brainid.core.tenant.domain.TenantCode;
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

class OrgUnitMemberRepositoryIntegrationTest {

    private static final long NODE_ID = 7;
    private static final long ALICE = 1001L;
    private static final long BOB = 1002L;
    private static final TestPostgres POSTGRES = new TestPostgres();

    private static PooledDataSource dataSource;
    private static SqlSessionFactory sqlSessionFactory;

    private SqlSession session;
    private MybatisTenantRepository tenantRepository;
    private MybatisOrgUnitRepository orgUnitRepository;
    private MybatisOrgUnitMemberRepository repository;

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
        orgUnitRepository = new MybatisOrgUnitRepository(
                session.getMapper(TenantMapper.class),
                session.getMapper(OrgUnitMapper.class));
        repository = new MybatisOrgUnitMemberRepository(
                session.getMapper(OrgUnitMapper.class),
                session.getMapper(OrgUnitMemberMapper.class));
    }

    @AfterEach
    void tearDown() {
        session.close();
    }

    @Test
    void addsMemberAndListsMembersOfOrgUnit() throws Exception {
        long tenantId = createTenant("acme");
        OrgUnit unit = orgUnitRepository.create(tenantId, null, "engineering", "Engineering");
        insertAccount(ALICE, "alice");
        insertAccount(BOB, "bob");

        OrgUnitMember member = repository.add(unit.id(), ALICE);

        assertThat(member.id()).isPositive();
        assertThat(member.orgUnitId()).isEqualTo(unit.id());
        assertThat(member.accountId()).isEqualTo(ALICE);
        assertThat(member.version()).isZero();
        assertThat(member.createdAt()).isNotNull();
        assertThat(member.updatedAt()).isEqualTo(member.createdAt());

        repository.add(unit.id(), BOB);

        assertThat(repository.listByOrgUnit(unit.id()))
                .extracting(OrgUnitMember::accountId)
                .containsExactly(ALICE, BOB);
        assertThat(repository.listByOrgUnit(unit.id()).getFirst().createdAt())
                .isEqualTo(member.createdAt().truncatedTo(ChronoUnit.MICROS));
    }

    @Test
    void listsMembersOfSeveralOrgUnits() throws Exception {
        long tenantId = createTenant("acme");
        OrgUnit engineering = orgUnitRepository.create(tenantId, null, "engineering", "Engineering");
        OrgUnit finance = orgUnitRepository.create(tenantId, null, "finance", "Finance");
        insertAccount(ALICE, "alice");
        insertAccount(BOB, "bob");
        repository.add(engineering.id(), ALICE);
        repository.add(finance.id(), BOB);

        List<OrgUnitMember> members = repository.listByOrgUnits(List.of(engineering.id(), finance.id()));

        assertThat(members).extracting(OrgUnitMember::accountId).containsExactly(ALICE, BOB);
        assertThat(repository.listByOrgUnits(List.of())).isEmpty();
    }

    @Test
    void removesMember() throws Exception {
        long tenantId = createTenant("acme");
        OrgUnit unit = orgUnitRepository.create(tenantId, null, "engineering", "Engineering");
        insertAccount(ALICE, "alice");
        repository.add(unit.id(), ALICE);

        repository.remove(unit.id(), ALICE);

        assertThat(repository.listByOrgUnit(unit.id())).isEmpty();
    }

    @Test
    void rejectsDuplicateMembership() throws Exception {
        long tenantId = createTenant("acme");
        OrgUnit unit = orgUnitRepository.create(tenantId, null, "engineering", "Engineering");
        insertAccount(ALICE, "alice");
        repository.add(unit.id(), ALICE);

        assertThatExceptionOfType(ConflictException.class)
                .isThrownBy(() -> repository.add(unit.id(), ALICE))
                .withMessage("account " + ALICE + " is already a member of org unit " + unit.id())
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(TenantErrorCodes.ORG_UNIT_MEMBER_EXISTS));
    }

    @Test
    void rejectsMemberForUnknownOrgUnit() throws Exception {
        insertAccount(ALICE, "alice");

        assertThatExceptionOfType(NotFoundException.class)
                .isThrownBy(() -> repository.add(999_999L, ALICE))
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(TenantErrorCodes.ORG_UNIT_NOT_FOUND));
        assertThatExceptionOfType(NotFoundException.class)
                .isThrownBy(() -> repository.listByOrgUnit(999_999L))
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(TenantErrorCodes.ORG_UNIT_NOT_FOUND));
    }

    @Test
    void rejectsMemberForUnknownAccount() throws Exception {
        long tenantId = createTenant("acme");
        OrgUnit unit = orgUnitRepository.create(tenantId, null, "engineering", "Engineering");

        assertThatExceptionOfType(NotFoundException.class)
                .isThrownBy(() -> repository.add(unit.id(), 999_999L))
                .satisfies(exception -> assertThat(exception.getCode())
                        .isEqualTo(TenantErrorCodes.ORG_UNIT_MEMBER_ACCOUNT_NOT_FOUND));
    }

    @Test
    void rejectsRemovingMissingMember() throws Exception {
        long tenantId = createTenant("acme");
        OrgUnit unit = orgUnitRepository.create(tenantId, null, "engineering", "Engineering");

        assertThatExceptionOfType(NotFoundException.class)
                .isThrownBy(() -> repository.remove(unit.id(), ALICE))
                .satisfies(exception -> assertThat(exception.getCode())
                        .isEqualTo(TenantErrorCodes.ORG_UNIT_MEMBER_NOT_FOUND));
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
        factory.getConfiguration().addMapper(OrgUnitMapper.class);
        factory.getConfiguration().addMapper(OrgUnitMemberMapper.class);
        return factory;
    }

    private static void clearTables() throws Exception {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            statement.executeUpdate("truncate table brainid_org_unit_members, brainid_org_units,"
                    + " brainid_tenant_members, brainid_tenants, brainid_accounts cascade");
        }
    }
}