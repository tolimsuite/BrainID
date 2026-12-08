package cn.tolim.brainid.core.tenant.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.temporal.ChronoUnit;
import java.util.Map;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.id.SnowflakeIdGenerator;
import cn.tolim.brainid.communal.data.config.AuditFieldHandler;
import cn.tolim.brainid.communal.data.config.SnowflakeIdentifierGenerator;
import cn.tolim.brainid.core.tenant.domain.Tenant;
import cn.tolim.brainid.core.tenant.domain.TenantCode;
import cn.tolim.brainid.core.tenant.domain.TenantProfile;
import cn.tolim.brainid.core.tenant.domain.TenantStatus;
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

class TenantRepositoryIntegrationTest {

    private static final long NODE_ID = 7;
    private static final TestPostgres POSTGRES = new TestPostgres();

    private static PooledDataSource dataSource;
    private static SqlSessionFactory sqlSessionFactory;

    private SqlSession session;
    private MybatisTenantRepository repository;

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
        clearTenants();
        session = sqlSessionFactory.openSession(true);
        repository = new MybatisTenantRepository(session.getMapper(TenantMapper.class));
    }

    @AfterEach
    void tearDown() {
        session.close();
    }

    @Test
    void createsTenantWithGeneratedIdentityAndAuditFields() {
        Tenant tenant = repository.create(TenantCode.of("acme"), "Acme Corporation");

        assertThat(tenant.id()).isPositive();
        assertThat(tenant.code()).isEqualTo(TenantCode.of("acme"));
        assertThat(tenant.name()).isEqualTo("Acme Corporation");
        assertThat(tenant.status()).isEqualTo(TenantStatus.ACTIVE);
        assertThat(tenant.createdAt()).isNotNull();
        assertThat(tenant.updatedAt()).isEqualTo(tenant.createdAt());
        assertThat(tenant.version()).isZero();

        Tenant loaded = repository.findById(tenant.id()).orElseThrow();
        assertThat(loaded.code()).isEqualTo(TenantCode.of("acme"));
        assertThat(loaded.name()).isEqualTo("Acme Corporation");
        assertThat(loaded.status()).isEqualTo(TenantStatus.ACTIVE);
        assertThat(loaded.createdAt()).isEqualTo(tenant.createdAt().truncatedTo(ChronoUnit.MICROS));
        assertThat(loaded.updatedAt()).isEqualTo(tenant.updatedAt().truncatedTo(ChronoUnit.MICROS));
        assertThat(loaded.version()).isZero();
    }

    @Test
    void findsTenantByCode() {
        Tenant tenant = repository.create(TenantCode.of("acme"), "Acme Corporation");

        Tenant loaded = repository.findByCode(TenantCode.of("acme")).orElseThrow();

        assertThat(loaded.id()).isEqualTo(tenant.id());
        assertThat(loaded.code()).isEqualTo(TenantCode.of("acme"));
    }

    @Test
    void returnsEmptyForUnknownTenant() {
        assertThat(repository.findById(999_999L)).isEmpty();
        assertThat(repository.findByCode(TenantCode.of("missing"))).isEmpty();
        assertThat(repository.findProfile(999_999L)).isEmpty();
    }

    @Test
    void rejectsDuplicateCodeIgnoringCase() {
        repository.create(TenantCode.of("acme"), "Acme Corporation");

        assertThatExceptionOfType(ConflictException.class)
                .isThrownBy(() -> repository.create(TenantCode.of(" ACME "), "Other Corporation"))
                .withMessage("tenant code is already taken")
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(TenantErrorCodes.TENANT_CODE_TAKEN));
    }

    @Test
    void rejectsBlankTenantName() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> repository.create(TenantCode.of("acme"), " "))
                .withMessage("tenant name must not be blank: \" \"");
    }

    @Test
    void createdTenantHasEmptyProfileMaps() {
        Tenant tenant = repository.create(TenantCode.of("acme"), "Acme Corporation");

        TenantProfile profile = repository.findProfile(tenant.id()).orElseThrow();

        assertThat(profile.tenantId()).isEqualTo(tenant.id());
        assertThat(profile.branding()).isEmpty();
        assertThat(profile.settings()).isEmpty();
        assertThat(profile.quota()).isEmpty();
        assertThat(profile.version()).isZero();
        assertThat(profile.createdAt()).isEqualTo(tenant.createdAt().truncatedTo(ChronoUnit.MICROS));
        assertThat(profile.updatedAt()).isEqualTo(tenant.updatedAt().truncatedTo(ChronoUnit.MICROS));
    }

    @Test
    void updatesProfileJsonbAndBumpsVersion() {
        Tenant tenant = repository.create(TenantCode.of("acme"), "Acme Corporation");
        Map<String, Object> branding = Map.of(
                "logoUrl", "https://cdn.example.com/acme.png",
                "theme", Map.of("accent", "#1f6feb"));
        Map<String, Object> settings = Map.of("locale", "en-US");
        Map<String, Object> quota = Map.of("maxSeats", 25, "ssoEnabled", true);

        TenantProfile updated = repository.updateProfile(tenant.id(), branding, settings, quota);

        assertThat(updated.tenantId()).isEqualTo(tenant.id());
        assertThat(updated.branding()).isEqualTo(branding);
        assertThat(updated.settings()).isEqualTo(settings);
        assertThat(updated.quota()).isEqualTo(quota);
        assertThat(updated.version()).isEqualTo(1);
        assertThat(updated.updatedAt()).isAfterOrEqualTo(updated.createdAt());

        TenantProfile loaded = repository.findProfile(tenant.id()).orElseThrow();
        assertThat(loaded.branding()).isEqualTo(branding);
        assertThat(loaded.settings()).isEqualTo(settings);
        assertThat(loaded.quota()).isEqualTo(quota);
        assertThat(loaded.version()).isEqualTo(1);
        assertThat(loaded.updatedAt()).isEqualTo(updated.updatedAt().truncatedTo(ChronoUnit.MICROS));
    }

    @Test
    void updateProfileReplacesWholeDocument() {
        Tenant tenant = repository.create(TenantCode.of("acme"), "Acme Corporation");
        repository.updateProfile(tenant.id(), Map.of("logoUrl", "first", "color", "#000000"), null, null);

        TenantProfile updated = repository.updateProfile(tenant.id(), Map.of("logoUrl", "second"), null, null);

        assertThat(updated.branding()).containsExactly(Map.entry("logoUrl", "second"));
        assertThat(updated.settings()).isEmpty();
        assertThat(updated.quota()).isEmpty();
        assertThat(updated.version()).isEqualTo(2);
    }

    @Test
    void storesEmptyJsonbObjectsWhenProfileMapsAreNull() throws Exception {
        Tenant tenant = repository.create(TenantCode.of("acme"), "Acme Corporation");

        TenantProfile updated = repository.updateProfile(tenant.id(), null, null, null);

        assertThat(updated.branding()).isEmpty();
        assertThat(updated.settings()).isEmpty();
        assertThat(updated.quota()).isEmpty();
        assertThat(updated.version()).isEqualTo(1);
        assertThat(storedJsonb(tenant.id(), "branding")).isEqualTo("{}");
        assertThat(storedJsonb(tenant.id(), "settings")).isEqualTo("{}");
        assertThat(storedJsonb(tenant.id(), "quota")).isEqualTo("{}");
    }

    @Test
    void rejectsProfileUpdateForUnknownTenant() {
        assertThatExceptionOfType(NotFoundException.class)
                .isThrownBy(() -> repository.updateProfile(999_999L, Map.of(), Map.of(), Map.of()))
                .withMessage("tenant not found: 999999")
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(TenantErrorCodes.TENANT_NOT_FOUND));
    }

    private static String storedJsonb(long tenantId, String column) throws Exception {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "select " + column + "::text from brainid_tenants where id = ?")) {
            statement.setLong(1, tenantId);
            try (ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                return resultSet.getString(1);
            }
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
        return factory;
    }

    private static void clearTenants() throws Exception {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            statement.executeUpdate("truncate table brainid_tenant_members, brainid_org_units, brainid_tenants cascade");
        }
    }
}