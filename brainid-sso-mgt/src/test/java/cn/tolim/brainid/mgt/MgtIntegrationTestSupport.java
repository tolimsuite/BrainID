package cn.tolim.brainid.mgt;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Map;

import javax.sql.DataSource;

import cn.dev33.satoken.filter.SaTokenContextFilterForJakartaServlet;
import cn.tolim.brainid.audit.service.AuditRecorder;
import cn.tolim.brainid.communal.core.contract.ApiVersion;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.communal.test.db.TestPostgres;
import cn.tolim.brainid.communal.test.redis.TestRedis;
import cn.tolim.brainid.communal.web.filter.RequestContextFilter;
import cn.tolim.brainid.communal.web.routing.ApiPrefixFilter;
import cn.tolim.brainid.core.identity.domain.Account;
import cn.tolim.brainid.core.identity.domain.LoginName;
import cn.tolim.brainid.core.identity.repository.LocalIdentityRepository;
import cn.tolim.brainid.mgt.log.service.SyncLogService;
import cn.tolim.brainid.mgt.monitor.web.ApiRequestLogFilter;
import cn.tolim.brainid.mgt.organization.persistence.OrganizationMemberMapper;
import cn.tolim.brainid.mgt.usergroup.persistence.UserGroupMemberMapper;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(classes = MgtApplication.class)
abstract class MgtIntegrationTestSupport {

    protected static final String LOGIN_NAME = "manager";
    protected static final String PASSWORD = "correct horse battery staple";

    private static final TestPostgres POSTGRES = new TestPostgres();
    private static final TestRedis REDIS = new TestRedis();

    static {
        try {
            POSTGRES.migrate(Path.of(System.getProperty("brainid.db.dir")));
        } catch (Exception e) {
            throw new IllegalStateException("cannot migrate the management test database", e);
        }
    }

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::jdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::username);
        registry.add("spring.datasource.password", POSTGRES::password);
        registry.add("spring.data.redis.host", () -> REDIS.host());
        registry.add("spring.data.redis.port", () -> REDIS.port());
        registry.add("sa-token.alone-redis.host", () -> REDIS.host());
        registry.add("sa-token.alone-redis.port", () -> REDIS.port());
        registry.add("spring.liquibase.enabled", () -> "false");
        registry.add("brainid.crypto.key-provider", () -> "memory");
        registry.add("brainid.data.node-id", () -> "1");
        registry.add("brainid.authentication.web.login-rate-limit.limit", () -> "100");
        registry.add("brainid.notify.sms.secret-id", () -> "test-secret-id");
        registry.add("brainid.notify.sms.secret-key", () -> "test-secret-key");
        registry.add("brainid.notify.sms.sdk-app-id", () -> "test-sdk-app-id");
        registry.add("brainid.notify.sms.sign-name", () -> "TestSign");
        registry.add("brainid.notify.sms.template-id", () -> "test-template-id");
    }

    @Autowired
    protected WebApplicationContext applicationContext;

    @Autowired
    protected RequestContextFilter requestContextFilter;

    @Autowired
    protected ApiPrefixFilter apiPrefixFilter;

    @Autowired
    protected ApiRequestLogFilter apiRequestLogFilter;

    @Autowired
    protected LocalIdentityRepository accounts;

    @Autowired
    protected CryptoFacade cryptoFacade;

    @Autowired
    protected JsonMapper jsonMapper;

    @Autowired
    protected org.springframework.data.redis.core.StringRedisTemplate redisTemplate;

    @Autowired
    protected OrganizationMemberMapper organizationMembers;

    @Autowired
    protected UserGroupMemberMapper userGroupMembers;

    @Autowired
    protected SyncLogService syncLogs;

    @Autowired
    protected AuditRecorder auditRecorder;

    @Autowired
    protected DataSource dataSource;

    protected MockMvc mockMvc;
    protected long accountId;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(this.applicationContext)
                .addFilters(new SaTokenContextFilterForJakartaServlet(),
                        this.requestContextFilter, this.apiPrefixFilter, this.apiRequestLogFilter)
                .build();
        Account account = this.accounts.findAccountByLoginName(LoginName.of(LOGIN_NAME))
                .orElseGet(() -> this.accounts.createAccount(LoginName.of(LOGIN_NAME), "Manager"));
        if (this.accounts.findPasswordCredential(account.id()).isEmpty()) {
            this.accounts.setPasswordCredential(account.id(), this.cryptoFacade.passwordHasher().hash(PASSWORD));
        }
        this.accountId = account.id();
    }

    protected final Session login() throws Exception {
        MvcResult login = this.mockMvc.perform(post(ApiVersion.path("auth/sessions"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(loginBody()))
                .andExpect(status().isCreated())
                .andReturn();
        Map<String, Object> session = session(login);
        return new Session((String) session.get("tokenName"), (String) session.get("tokenValue"));
    }

    protected final String loginBody() throws Exception {
        return this.jsonMapper.writeValueAsString(Map.of("loginName", LOGIN_NAME, "password", PASSWORD));
    }

    @SuppressWarnings("unchecked")
    protected final Map<String, Object> session(MvcResult result) throws Exception {
        Map<String, Object> body = this.jsonMapper.readValue(result.getResponse().getContentAsByteArray(), Map.class);
        return (Map<String, Object>) body.get("session");
    }

    protected final void insertVerificationRecord(
            long id, String channel, String sendProvider, String business, String recipient,
            String code, String status, int attempts, String requestIp) throws Exception {
        Instant now = Instant.now();
        try (Connection connection = this.dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "INSERT INTO brainid_verification_code_records (id, sent_at, channel, "
                             + "send_provider, business, recipient, code_digest, code_sealed, message, "
                             + "status, attempts, verified_at, request_ip) "
                             + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
            statement.setLong(1, id);
            statement.setObject(2, OffsetDateTime.ofInstant(now, ZoneOffset.UTC));
            statement.setString(3, channel);
            statement.setString(4, sendProvider);
            statement.setString(5, business);
            statement.setString(6, recipient);
            statement.setString(7, this.cryptoFacade.digests().sha256Hex(code));
            statement.setString(8, this.cryptoFacade.seal("verification-code-records", code));
            statement.setString(9, "您的验证码为：" + code);
            statement.setString(10, status);
            statement.setInt(11, attempts);
            statement.setObject(12, "verified".equals(status)
                    ? OffsetDateTime.ofInstant(now, ZoneOffset.UTC)
                    : null);
            statement.setString(13, requestIp);
            statement.executeUpdate();
        }
    }

    protected final void insertBinding(long id, String provider, String externalId) throws Exception {
        Instant now = Instant.now();
        try (Connection connection = this.dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "INSERT INTO brainid_identity_bindings "
                             + "(id, account_id, provider, external_id, version, created_at, updated_at) "
                             + "VALUES (?, ?, ?, ?, 0, ?, ?)")) {
            statement.setLong(1, id);
            statement.setLong(2, this.accountId);
            statement.setString(3, provider);
            statement.setString(4, externalId);
            statement.setObject(5, OffsetDateTime.ofInstant(now, ZoneOffset.UTC));
            statement.setObject(6, OffsetDateTime.ofInstant(now, ZoneOffset.UTC));
            statement.executeUpdate();
        }
    }

    protected final void deleteBinding(long id) throws Exception {
        try (Connection connection = this.dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "DELETE FROM brainid_identity_bindings WHERE id = ?")) {
            statement.setLong(1, id);
            statement.executeUpdate();
        }
    }

    protected final void insertAuthorization(String id, long applicationId) throws Exception {
        Instant now = Instant.now();
        try (Connection connection = this.dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "INSERT INTO oauth2_authorization (id, registered_client_id, principal_name, "
                             + "authorization_grant_type, authorized_scopes, access_token_type, "
                             + "access_token_issued_at, access_token_expires_at, refresh_token_expires_at) "
                             + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
            statement.setString(1, id);
            statement.setString(2, Long.toString(applicationId));
            statement.setString(3, Long.toString(this.accountId));
            statement.setString(4, "authorization_code");
            statement.setString(5, "openid,profile");
            statement.setString(6, "Bearer");
            statement.setObject(7, OffsetDateTime.ofInstant(now, ZoneOffset.UTC));
            statement.setObject(8, OffsetDateTime.ofInstant(now.plusSeconds(3600), ZoneOffset.UTC));
            statement.setObject(9, OffsetDateTime.ofInstant(now.plusSeconds(86_400), ZoneOffset.UTC));
            statement.executeUpdate();
        }
    }

    protected record Session(String tokenName, String tokenValue) {
    }
}