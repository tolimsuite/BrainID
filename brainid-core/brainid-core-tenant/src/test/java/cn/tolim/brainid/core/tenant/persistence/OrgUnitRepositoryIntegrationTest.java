package cn.tolim.brainid.core.tenant.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Statement;
import java.time.temporal.ChronoUnit;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.core.id.SnowflakeIdGenerator;
import cn.tolim.brainid.communal.data.config.AuditFieldHandler;
import cn.tolim.brainid.communal.data.config.SnowflakeIdentifierGenerator;
import cn.tolim.brainid.core.tenant.domain.OrgUnit;
import cn.tolim.brainid.core.tenant.domain.OrgUnitStatus;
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

class OrgUnitRepositoryIntegrationTest {

    private static final long NODE_ID = 7;
    private static final TestPostgres POSTGRES = new TestPostgres();

    private static PooledDataSource dataSource;
    private static SqlSessionFactory sqlSessionFactory;

    private SqlSession session;
    private MybatisTenantRepository tenantRepository;
    private MybatisOrgUnitRepository repository;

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
        repository = new MybatisOrgUnitRepository(
                session.getMapper(TenantMapper.class),
                session.getMapper(OrgUnitMapper.class));
    }

    @AfterEach
    void tearDown() {
        session.close();
    }

    @Test
    void createsRootOrgUnitAndFindsIt() {
        long tenantId = createTenant("acme");

        OrgUnit root = repository.create(tenantId, null, "engineering", "Engineering");

        assertThat(root.id()).isPositive();
        assertThat(root.tenantId()).isEqualTo(tenantId);
        assertThat(root.parentId()).isNull();
        assertThat(root.code()).isEqualTo("engineering");
        assertThat(root.name()).isEqualTo("Engineering");
        assertThat(root.status()).isEqualTo(OrgUnitStatus.ACTIVE);
        assertThat(root.version()).isZero();
        assertThat(root.createdAt()).isNotNull();
        assertThat(root.updatedAt()).isEqualTo(root.createdAt());

        OrgUnit byId = repository.findById(root.id()).orElseThrow();
        assertThat(byId.code()).isEqualTo("engineering");
        assertThat(byId.parentId()).isNull();
        assertThat(byId.createdAt()).isEqualTo(root.createdAt().truncatedTo(ChronoUnit.MICROS));

        OrgUnit byCode = repository.findByTenantAndCode(tenantId, "engineering").orElseThrow();
        assertThat(byCode.id()).isEqualTo(root.id());
    }

    @Test
    void createsChildOrgUnitUnderParent() {
        long tenantId = createTenant("acme");
        OrgUnit root = repository.create(tenantId, null, "engineering", "Engineering");

        OrgUnit child = repository.create(tenantId, root.id(), "platform", "Platform");

        assertThat(child.parentId()).isEqualTo(root.id());
        assertThat(child.status()).isEqualTo(OrgUnitStatus.ACTIVE);
        assertThat(repository.findById(child.id()).orElseThrow().parentId()).isEqualTo(root.id());
    }

    @Test
    void listsOrgUnitsOfTenantOrderedByCode() {
        long acme = createTenant("acme");
        long globex = createTenant("globex");
        repository.create(acme, null, "sales", "Sales");
        repository.create(acme, null, "engineering", "Engineering");
        repository.create(acme, null, "finance", "Finance");
        repository.create(globex, null, "engineering", "Engineering");

        assertThat(repository.listByTenant(acme))
                .extracting(OrgUnit::code)
                .containsExactly("engineering", "finance", "sales");
        assertThat(repository.listByTenant(globex))
                .extracting(OrgUnit::code)
                .containsExactly("engineering");
        assertThat(repository.listByTenant(999_999L)).isEmpty();
        assertThat(repository.findById(999_999L)).isEmpty();
        assertThat(repository.findByTenantAndCode(acme, "missing")).isEmpty();
    }

    @Test
    void allowsSameCodeInDifferentTenants() {
        long acme = createTenant("acme");
        long globex = createTenant("globex");

        OrgUnit acmeUnit = repository.create(acme, null, "engineering", "Engineering");
        OrgUnit globexUnit = repository.create(globex, null, "engineering", "Engineering");

        assertThat(globexUnit.id()).isNotEqualTo(acmeUnit.id());
        assertThat(repository.findByTenantAndCode(globex, "engineering").orElseThrow().id())
                .isEqualTo(globexUnit.id());
    }

    @Test
    void rejectsDuplicateCodeWithinTenant() {
        long tenantId = createTenant("acme");
        repository.create(tenantId, null, "engineering", "Engineering");

        assertThatExceptionOfType(ConflictException.class)
                .isThrownBy(() -> repository.create(tenantId, null, "engineering", "Engineering Platform"))
                .withMessage("org unit code \"engineering\" is already taken in tenant " + tenantId)
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(TenantErrorCodes.ORG_UNIT_CODE_TAKEN));
    }

    @Test
    void rejectsParentFromAnotherTenant() {
        long acme = createTenant("acme");
        long globex = createTenant("globex");
        OrgUnit acmeRoot = repository.create(acme, null, "engineering", "Engineering");

        assertThatExceptionOfType(ValidationException.class)
                .isThrownBy(() -> repository.create(globex, acmeRoot.id(), "platform", "Platform"))
                .withMessage("org unit parent " + acmeRoot.id() + " belongs to a different tenant")
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(TenantErrorCodes.ORG_UNIT_PARENT_TENANT_MISMATCH));
        assertThat(repository.findByTenantAndCode(globex, "platform")).isEmpty();
    }

    @Test
    void rejectsUnknownParent() {
        long tenantId = createTenant("acme");

        assertThatExceptionOfType(NotFoundException.class)
                .isThrownBy(() -> repository.create(tenantId, 999_999L, "platform", "Platform"))
                .withMessage("org unit parent not found: 999999")
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(TenantErrorCodes.ORG_UNIT_PARENT_NOT_FOUND));
        assertThat(repository.findByTenantAndCode(tenantId, "platform")).isEmpty();
    }

    @Test
    void rejectsOrgUnitForUnknownTenant() {
        assertThatExceptionOfType(NotFoundException.class)
                .isThrownBy(() -> repository.create(999_999L, null, "engineering", "Engineering"))
                .withMessage("tenant not found: 999999")
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(TenantErrorCodes.TENANT_NOT_FOUND));
    }

    @Test
    void rejectsBlankCodeAndName() {
        long tenantId = createTenant("acme");

        assertThatIllegalArgumentException()
                .isThrownBy(() -> repository.create(tenantId, null, " ", "Engineering"))
                .withMessage("org unit code must not be blank: \" \"");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> repository.create(tenantId, null, "engineering", "  "))
                .withMessage("org unit name must not be blank: \"  \"");
    }

    @Test
    void renamesOrgUnit() {
        long tenantId = createTenant("acme");
        OrgUnit root = repository.create(tenantId, null, "engineering", "Engineering");

        OrgUnit renamed = repository.rename(root.id(), " Engineering Platform ");

        assertThat(renamed.name()).isEqualTo("Engineering Platform");
        assertThat(renamed.code()).isEqualTo("engineering");
        assertThat(renamed.version()).isEqualTo(1);
        assertThat(repository.findById(root.id()).orElseThrow().name())
                .isEqualTo("Engineering Platform");
    }

    @Test
    void rejectsRenamingToBlankNameOrUnknownOrgUnit() {
        long tenantId = createTenant("acme");
        OrgUnit root = repository.create(tenantId, null, "engineering", "Engineering");

        assertThatIllegalArgumentException()
                .isThrownBy(() -> repository.rename(root.id(), "  "))
                .withMessage("org unit name must not be blank: \"  \"");
        assertThatExceptionOfType(NotFoundException.class)
                .isThrownBy(() -> repository.rename(999_999L, "Platform"))
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(TenantErrorCodes.ORG_UNIT_NOT_FOUND));
    }

    @Test
    void disablesOrgUnit() {
        long tenantId = createTenant("acme");
        OrgUnit root = repository.create(tenantId, null, "engineering", "Engineering");

        OrgUnit disabled = repository.updateStatus(root.id(), OrgUnitStatus.DISABLED);

        assertThat(disabled.status()).isEqualTo(OrgUnitStatus.DISABLED);
        assertThat(disabled.version()).isEqualTo(1);
        OrgUnit loaded = repository.findById(root.id()).orElseThrow();
        assertThat(loaded.status()).isEqualTo(OrgUnitStatus.DISABLED);
        assertThat(loaded.version()).isEqualTo(1);
    }

    @Test
    void rejectsStatusUpdateForUnknownOrgUnit() {
        assertThatExceptionOfType(NotFoundException.class)
                .isThrownBy(() -> repository.updateStatus(999_999L, OrgUnitStatus.DISABLED))
                .withMessage("org unit not found: 999999")
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(TenantErrorCodes.ORG_UNIT_NOT_FOUND));
    }

    private long createTenant(String code) {
        Tenant tenant = tenantRepository.create(TenantCode.of(code), code.toUpperCase());
        return tenant.id();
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
        return factory;
    }

    private static void clearTables() throws Exception {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            statement.executeUpdate("truncate table brainid_tenant_members, brainid_org_units, brainid_tenants cascade");
        }
    }
}