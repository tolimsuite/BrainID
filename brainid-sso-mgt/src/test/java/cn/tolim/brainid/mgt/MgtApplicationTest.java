package cn.tolim.brainid.mgt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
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
import cn.tolim.brainid.communal.core.contract.ApiVersion;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.communal.test.db.TestPostgres;
import cn.tolim.brainid.communal.test.redis.TestRedis;
import cn.tolim.brainid.communal.web.error.WebErrorCodes;
import cn.tolim.brainid.communal.web.filter.RequestContextFilter;
import cn.tolim.brainid.audit.event.AuditOutcome;
import cn.tolim.brainid.audit.service.AuditRecorder;
import cn.tolim.brainid.communal.web.routing.ApiPrefixFilter;
import cn.tolim.brainid.mgt.log.service.SyncLogService;
import cn.tolim.brainid.mgt.monitor.web.ApiRequestLogFilter;
import cn.tolim.brainid.mgt.organization.persistence.OrganizationMemberEntity;
import cn.tolim.brainid.mgt.organization.persistence.OrganizationMemberMapper;
import cn.tolim.brainid.mgt.usergroup.persistence.UserGroupMemberEntity;
import cn.tolim.brainid.mgt.usergroup.persistence.UserGroupMemberMapper;
import cn.tolim.brainid.core.identity.domain.Account;
import cn.tolim.brainid.core.identity.domain.LoginName;
import cn.tolim.brainid.core.identity.repository.LocalIdentityRepository;
import cn.tolim.brainid.core.session.error.SessionErrorCodes;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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
class MgtApplicationTest {

    private static final String LOGIN_NAME = "manager";
    private static final String PASSWORD = "correct horse battery staple";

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
    private WebApplicationContext applicationContext;

    @Autowired
    private RequestContextFilter requestContextFilter;

    @Autowired
    private ApiPrefixFilter apiPrefixFilter;

    @Autowired
    private ApiRequestLogFilter apiRequestLogFilter;

    @Autowired
    private LocalIdentityRepository accounts;

    @Autowired
    private CryptoFacade cryptoFacade;

    @Autowired
    private JsonMapper jsonMapper;

    @Autowired
    private org.springframework.data.redis.core.StringRedisTemplate redisTemplate;

    @Autowired
    private OrganizationMemberMapper organizationMembers;

    @Autowired
    private UserGroupMemberMapper userGroupMembers;

    @Autowired
    private SyncLogService syncLogs;

    @Autowired
    private AuditRecorder auditRecorder;

    @Autowired
    private DataSource dataSource;


    private MockMvc mockMvc;
    private long accountId;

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

    @Test
    void rejectsAnAnonymousCurrentSessionRequest() throws Exception {
        this.mockMvc.perform(get(ApiVersion.path("auth/sessions/current")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(SessionErrorCodes.LOGIN_REQUIRED));
    }

    @Test
    void logsInReadsAndRevokesTheSession() throws Exception {
        MvcResult login = this.mockMvc.perform(post(ApiVersion.path("auth/sessions"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(loginBody()))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", ApiVersion.path("auth/sessions/current")))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.session.tokenName").value("brainid-sso"))
                .andExpect(jsonPath("$.session.tokenValue").isNotEmpty())
                .andExpect(jsonPath("$.loginName").value(LOGIN_NAME))
                .andReturn();

        Map<String, Object> session = session(login);
        String tokenName = (String) session.get("tokenName");
        String tokenValue = (String) session.get("tokenValue");

        this.mockMvc.perform(get(ApiVersion.path("auth/sessions/current")).header(tokenName, tokenValue))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.loginId").value(Long.toString(this.accountId)))
                .andExpect(jsonPath("$.loginName").value(LOGIN_NAME));

        this.mockMvc.perform(delete(ApiVersion.path("auth/sessions/current")).header(tokenName, tokenValue))
                .andExpect(status().isNoContent());

        this.mockMvc.perform(get(ApiVersion.path("auth/sessions/current")).header(tokenName, tokenValue))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(SessionErrorCodes.LOGIN_REQUIRED));
    }

    @Test
    void returnsTheDashboardOverviewForAnAuthenticatedSession() throws Exception {
        MvcResult login = this.mockMvc.perform(post(ApiVersion.path("auth/sessions"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(loginBody()))
                .andExpect(status().isCreated())
                .andReturn();
        Map<String, Object> session = session(login);
        String tokenName = (String) session.get("tokenName");
        String tokenValue = (String) session.get("tokenValue");

        this.mockMvc.perform(get(ApiVersion.path("mgt/dashboard/overview"))
                        .header(tokenName, tokenValue)
                        .queryParam("days", "7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accounts").isNotEmpty())
                .andExpect(jsonPath("$.todayLogins").isNotEmpty())
                .andExpect(jsonPath("$.trend.length()").value(7))
                .andExpect(jsonPath("$.trend[0].success").isNotEmpty())
                .andExpect(jsonPath("$.successRate").isNumber())
                .andExpect(jsonPath("$.loginMethods[0].method").value("PASSWORD"))
                .andExpect(jsonPath("$.recentLogins").isArray());
    }

    @Test
    void returnsTheSecurityOverviewForAnAuthenticatedSession() throws Exception {
        this.mockMvc.perform(post(ApiVersion.path("auth/sessions"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(
                                Map.of("loginName", LOGIN_NAME, "password", "wrong-password"))))
                .andExpect(status().isUnauthorized());

        MvcResult login = this.mockMvc.perform(post(ApiVersion.path("auth/sessions"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(loginBody()))
                .andExpect(status().isCreated())
                .andReturn();
        Map<String, Object> session = session(login);
        String tokenName = (String) session.get("tokenName");
        String tokenValue = (String) session.get("tokenValue");

        this.mockMvc.perform(get(ApiVersion.path("mgt/dashboard/security"))
                        .header(tokenName, tokenValue)
                        .queryParam("days", "7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.failures").isNotEmpty())
                .andExpect(jsonPath("$.failureTrend.length()").value(7))
                .andExpect(jsonPath("$.failureReasons[0].reason").value("INVALID_CREDENTIALS"))
                .andExpect(jsonPath("$.recentFailures").isArray());
    }

    @Test
    void returnsTheHostMonitorOverviewForAnAuthenticatedSession() throws Exception {
        MvcResult login = this.mockMvc.perform(post(ApiVersion.path("auth/sessions"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(loginBody()))
                .andExpect(status().isCreated())
                .andReturn();
        Map<String, Object> session = session(login);
        String tokenName = (String) session.get("tokenName");
        String tokenValue = (String) session.get("tokenValue");

        this.mockMvc.perform(get(ApiVersion.path("mgt/monitor/host"))
                        .header(tokenName, tokenValue))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.processUptimeSeconds").isNotEmpty())
                .andExpect(jsonPath("$.host.hostname").isNotEmpty())
                .andExpect(jsonPath("$.cpu.totalPercent").isNumber())
                .andExpect(jsonPath("$.trend").isArray());
    }

    @Test
    void returnsTheRedisMonitorOverviewForAnAuthenticatedSession() throws Exception {
        MvcResult login = this.mockMvc.perform(post(ApiVersion.path("auth/sessions"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(loginBody()))
                .andExpect(status().isCreated())
                .andReturn();
        Map<String, Object> session = session(login);
        String tokenName = (String) session.get("tokenName");
        String tokenValue = (String) session.get("tokenValue");

        this.mockMvc.perform(get(ApiVersion.path("mgt/monitor/redis"))
                        .header(tokenName, tokenValue))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.connectedClients").isNumber())
                .andExpect(jsonPath("$.maxClients").isNumber())
                .andExpect(jsonPath("$.usedMemory").isNotEmpty())
                .andExpect(jsonPath("$.commands").isArray())
                .andExpect(jsonPath("$.trend").isArray());
    }

    @Test
    void returnsTheApiRequestBoardForAnAuthenticatedSession() throws Exception {
        MvcResult login = this.mockMvc.perform(post(ApiVersion.path("auth/sessions"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(loginBody()))
                .andExpect(status().isCreated())
                .andReturn();
        Map<String, Object> session = session(login);
        String tokenName = (String) session.get("tokenName");
        String tokenValue = (String) session.get("tokenValue");

        this.mockMvc.perform(get(ApiVersion.path("mgt/dashboard/overview"))
                        .header(tokenName, tokenValue))
                .andExpect(status().isOk());

        this.mockMvc.perform(get(ApiVersion.path("mgt/monitor/api-requests"))
                        .header(tokenName, tokenValue)
                        .queryParam("range", "7d"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.todayRequests").isNotEmpty())
                .andExpect(jsonPath("$.monthRequests").isNotEmpty())
                .andExpect(jsonPath("$.totalRequests").isNotEmpty())
                .andExpect(jsonPath("$.granularity").value("day"))
                .andExpect(jsonPath("$.trend.length()").value(7))
                .andExpect(jsonPath("$.durationBuckets.length()").value(4))
                .andExpect(jsonPath("$.topPaths[?(@.path == '" + ApiVersion.path("mgt/dashboard/overview")
                        + "')].requests").isNotEmpty());
    }

    @Test
    void rejectsUnknownApiRequestBoardRanges() throws Exception {
        MvcResult login = this.mockMvc.perform(post(ApiVersion.path("auth/sessions"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(loginBody()))
                .andExpect(status().isCreated())
                .andReturn();
        Map<String, Object> session = session(login);
        String tokenName = (String) session.get("tokenName");
        String tokenValue = (String) session.get("tokenValue");

        this.mockMvc.perform(get(ApiVersion.path("mgt/monitor/api-requests"))
                        .header(tokenName, tokenValue)
                        .queryParam("range", "quarter"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(WebErrorCodes.INVALID_REQUEST));
    }

    @Test
    void listsApiRequestLogsAndDeletesOneById() throws Exception {
        MvcResult login = this.mockMvc.perform(post(ApiVersion.path("auth/sessions"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(loginBody()))
                .andExpect(status().isCreated())
                .andReturn();
        Map<String, Object> session = session(login);
        String tokenName = (String) session.get("tokenName");
        String tokenValue = (String) session.get("tokenValue");

        this.mockMvc.perform(get(ApiVersion.path("mgt/dashboard/overview"))
                        .header(tokenName, tokenValue))
                .andExpect(status().isOk());

        MvcResult listed = this.mockMvc.perform(get(ApiVersion.path("mgt/monitor/api-request-logs"))
                        .header(tokenName, tokenValue)
                        .queryParam("path", ApiVersion.path("mgt/dashboard/overview"))
                        .queryParam("sort", "time")
                        .queryParam("page", "1")
                        .queryParam("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(10))
                .andExpect(jsonPath("$.total").isNotEmpty())
                .andExpect(jsonPath("$.items[0].method").value("GET"))
                .andExpect(jsonPath("$.items[0].path").value(ApiVersion.path("mgt/dashboard/overview")))
                .andExpect(jsonPath("$.items[0].adminId").value(String.valueOf(this.accountId)))
                .andReturn();

        String id = this.jsonMapper.readTree(listed.getResponse().getContentAsString())
                .get("items").get(0).get("id").asText();
        this.mockMvc.perform(post(ApiVersion.path("mgt/monitor/api-request-logs/delete"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content("{\"ids\":[\"" + id + "\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deleted").value("1"));

        this.mockMvc.perform(get(ApiVersion.path("mgt/monitor/api-request-logs"))
                        .header(tokenName, tokenValue)
                        .queryParam("requestId", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value("0"))
                .andExpect(jsonPath("$.items.length()").value(0));
    }

    @Test
    void rejectsInvalidApiRequestLogFilters() throws Exception {
        MvcResult login = this.mockMvc.perform(post(ApiVersion.path("auth/sessions"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(loginBody()))
                .andExpect(status().isCreated())
                .andReturn();
        Map<String, Object> session = session(login);
        String tokenName = (String) session.get("tokenName");
        String tokenValue = (String) session.get("tokenValue");

        this.mockMvc.perform(get(ApiVersion.path("mgt/monitor/api-request-logs"))
                        .header(tokenName, tokenValue)
                        .queryParam("requestId", "not-a-number"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(WebErrorCodes.INVALID_REQUEST));

        this.mockMvc.perform(post(ApiVersion.path("mgt/monitor/api-request-logs/delete-range"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(WebErrorCodes.INVALID_REQUEST));
    }

    @Test
    void exportsApiRequestLogsAsCsv() throws Exception {
        MvcResult login = this.mockMvc.perform(post(ApiVersion.path("auth/sessions"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(loginBody()))
                .andExpect(status().isCreated())
                .andReturn();
        Map<String, Object> session = session(login);
        String tokenName = (String) session.get("tokenName");
        String tokenValue = (String) session.get("tokenValue");

        this.mockMvc.perform(get(ApiVersion.path("mgt/dashboard/overview"))
                        .header(tokenName, tokenValue))
                .andExpect(status().isOk());

        MvcResult exported = this.mockMvc.perform(get(ApiVersion.path("mgt/monitor/api-request-logs/export"))
                        .header(tokenName, tokenValue)
                        .queryParam("path", ApiVersion.path("mgt/dashboard/overview")))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "text/csv;charset=UTF-8"))
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("attachment")))
                .andReturn();

        String csv = exported.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(csv)
                .startsWith("\uFEFFrequest_id,occurred_at,method,path,status,duration_ms")
                .contains(ApiVersion.path("mgt/dashboard/overview"));
    }

    @Test
    void rejectsAnonymousApiRequestBoardRequests() throws Exception {
        this.mockMvc.perform(get(ApiVersion.path("mgt/monitor/api-requests")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(SessionErrorCodes.LOGIN_REQUIRED));
    }

    @Test
    void listsAndReadsRedisKeys() throws Exception {
        this.redisTemplate.opsForValue().set("board:test:key", "hello");

        MvcResult login = this.mockMvc.perform(post(ApiVersion.path("auth/sessions"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(loginBody()))
                .andExpect(status().isCreated())
                .andReturn();
        Map<String, Object> session = session(login);
        String tokenName = (String) session.get("tokenName");
        String tokenValue = (String) session.get("tokenValue");

        this.mockMvc.perform(get(ApiVersion.path("mgt/monitor/redis/keys"))
                        .header(tokenName, tokenValue)
                        .queryParam("pattern", "board:test:*")
                        .queryParam("count", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.keys[0].name").value("board:test:key"))
                .andExpect(jsonPath("$.keys[0].type").value("string"));

        this.mockMvc.perform(get(ApiVersion.path("mgt/monitor/redis/keys/value"))
                        .header(tokenName, tokenValue)
                        .queryParam("key", "board:test:key"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("string"))
                .andExpect(jsonPath("$.value").value("hello"));
    }

    @Test
    void createsUpdatesAndDeletesRedisKeys() throws Exception {
        MvcResult login = this.mockMvc.perform(post(ApiVersion.path("auth/sessions"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(loginBody()))
                .andExpect(status().isCreated())
                .andReturn();
        Map<String, Object> session = session(login);
        String tokenName = (String) session.get("tokenName");
        String tokenValue = (String) session.get("tokenValue");

        this.mockMvc.perform(post(ApiVersion.path("mgt/monitor/redis/keys"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "key", "board:test:crud", "value", "v1", "ttlSeconds", 120))))
                .andExpect(status().isNoContent());

        this.mockMvc.perform(get(ApiVersion.path("mgt/monitor/redis/keys"))
                        .header(tokenName, tokenValue)
                        .queryParam("pattern", "board:test:crud")
                        .queryParam("exact", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.keys[0].name").value("board:test:crud"))
                .andExpect(jsonPath("$.keys[0].type").value("string"));

        this.mockMvc.perform(put(ApiVersion.path("mgt/monitor/redis/keys/value"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "key", "board:test:crud", "value", "v2"))))
                .andExpect(status().isNoContent());

        this.mockMvc.perform(get(ApiVersion.path("mgt/monitor/redis/keys/value"))
                        .header(tokenName, tokenValue)
                        .queryParam("key", "board:test:crud"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.value").value("v2"));

        this.mockMvc.perform(put(ApiVersion.path("mgt/monitor/redis/keys/ttl"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "key", "board:test:crud", "ttlSeconds", -1))))
                .andExpect(status().isNoContent());

        this.mockMvc.perform(delete(ApiVersion.path("mgt/monitor/redis/keys"))
                        .header(tokenName, tokenValue)
                        .queryParam("key", "board:test:crud"))
                .andExpect(status().isNoContent());

        this.mockMvc.perform(get(ApiVersion.path("mgt/monitor/redis/keys/value"))
                        .header(tokenName, tokenValue)
                        .queryParam("key", "board:test:crud"))
                .andExpect(status().isNotFound());

        this.redisTemplate.opsForValue().set("board:test:batch1", "a");
        this.redisTemplate.opsForValue().set("board:test:batch2", "b");
        this.mockMvc.perform(post(ApiVersion.path("mgt/monitor/redis/keys/delete"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "keys", java.util.List.of("board:test:batch1", "board:test:batch2")))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deleted").value(2));
    }

    @Test
    void rejectsAnonymousRedisKeyRequests() throws Exception {
        this.mockMvc.perform(get(ApiVersion.path("mgt/monitor/redis/keys")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(SessionErrorCodes.LOGIN_REQUIRED));
        this.mockMvc.perform(get(ApiVersion.path("mgt/monitor/redis/keys/value"))
                        .queryParam("key", "board:test:key"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(SessionErrorCodes.LOGIN_REQUIRED));
    }

    @Test
    void rejectsAnonymousRedisMonitorRequests() throws Exception {
        this.mockMvc.perform(get(ApiVersion.path("mgt/monitor/redis")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(SessionErrorCodes.LOGIN_REQUIRED));
    }

    @Test
    void rejectsAnonymousHostMonitorRequests() throws Exception {
        this.mockMvc.perform(get(ApiVersion.path("mgt/monitor/host")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(SessionErrorCodes.LOGIN_REQUIRED));
    }

    @Test
    void rejectsAnonymousSecurityRequests() throws Exception {
        this.mockMvc.perform(get(ApiVersion.path("mgt/dashboard/security")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(SessionErrorCodes.LOGIN_REQUIRED));
    }

    @Test
    void rejectsAnonymousDashboardRequests() throws Exception {
        this.mockMvc.perform(get(ApiVersion.path("mgt/dashboard/overview")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(SessionErrorCodes.LOGIN_REQUIRED));
    }

    @Test
    void rejectsAMalformedLoginNameBeforeAuthentication() throws Exception {
        this.mockMvc.perform(post(ApiVersion.path("auth/sessions"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content("{\"loginName\":\"a\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(WebErrorCodes.INVALID_REQUEST));
    }

    @Test
    void managesPlatformIntegrationsAndKeepsSecretsSealed() throws Exception {
        MvcResult login = this.mockMvc.perform(post(ApiVersion.path("auth/sessions"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(loginBody()))
                .andExpect(status().isCreated())
                .andReturn();
        Map<String, Object> session = session(login);
        String tokenName = (String) session.get("tokenName");
        String tokenValue = (String) session.get("tokenValue");

        this.mockMvc.perform(put(ApiVersion.path("mgt/integrations/platforms/feishu/login"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "appId", "cli_test",
                                "secret", "feishu-secret",
                                "config", Map.of("redirectUri", "https://example.com/callback"),
                                "enabled", true))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.provider").value("feishu"))
                .andExpect(jsonPath("$.purpose").value("login"))
                .andExpect(jsonPath("$.hasSecret").value(true))
                .andExpect(jsonPath("$.appId").value("cli_test"));

        this.mockMvc.perform(put(ApiVersion.path("mgt/integrations/platforms/dingtalk/sync"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "appId", "ding_test",
                                "secret", "ding-secret",
                                "corpId", "corp-1",
                                "agentId", "agent-1",
                                "enabled", false))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.provider").value("dingtalk"))
                .andExpect(jsonPath("$.purpose").value("sync"))
                .andExpect(jsonPath("$.corpId").value("corp-1"));

        MvcResult integrations = this.mockMvc.perform(
                        get(ApiVersion.path("mgt/integrations/platforms"))
                                .header(tokenName, tokenValue))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].hasSecret").value(true))
                .andReturn();
        assertThat(integrations.getResponse().getContentAsString()).doesNotContain("feishu-secret");
        assertThat(integrations.getResponse().getContentAsString()).doesNotContain("ding-secret");
    }

    @Test
    void rejectsUnsupportedPlatformIntegrationCoordinates() throws Exception {
        MvcResult login = this.mockMvc.perform(post(ApiVersion.path("auth/sessions"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(loginBody()))
                .andExpect(status().isCreated())
                .andReturn();
        Map<String, Object> session = session(login);
        String tokenName = (String) session.get("tokenName");
        String tokenValue = (String) session.get("tokenValue");

        this.mockMvc.perform(put(ApiVersion.path("mgt/integrations/platforms/other/login"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "appId", "cli_test", "secret", "x", "enabled", true))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(WebErrorCodes.INVALID_REQUEST));
    }

    @Test
    void managesTheOrganizationTreeOrderingFiltersAndExport() throws Exception {
        MvcResult login = this.mockMvc.perform(post(ApiVersion.path("auth/sessions"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(loginBody()))
                .andExpect(status().isCreated())
                .andReturn();
        Map<String, Object> session = session(login);
        String tokenName = (String) session.get("tokenName");
        String tokenValue = (String) session.get("tokenValue");

        MvcResult rootCreated = this.mockMvc.perform(post(ApiVersion.path("mgt/organizations"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "name", "凉云网络科技总公司", "code", "ROOT", "status", "normal"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("ROOT"))
                .andExpect(jsonPath("$.effectiveStatus").value("normal"))
                .andReturn();
        long rootId = this.jsonMapper.readTree(rootCreated.getResponse().getContentAsString())
                .get("id").asLong();

        MvcResult childCreated = this.mockMvc.perform(post(ApiVersion.path("mgt/organizations"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "parentId", rootId, "name", "开发部", "code", "DEV", "status", "inherit"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.effectiveStatus").value("normal"))
                .andReturn();
        long childId = this.jsonMapper.readTree(childCreated.getResponse().getContentAsString())
                .get("id").asLong();

        MvcResult secondRoot = this.mockMvc.perform(post(ApiVersion.path("mgt/organizations"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "name", "凉云北京分公司", "code", "BEIJING", "status", "normal"))))
                .andExpect(status().isCreated())
                .andReturn();
        long secondRootId = this.jsonMapper.readTree(secondRoot.getResponse().getContentAsString())
                .get("id").asLong();

        this.mockMvc.perform(get(ApiVersion.path("mgt/organizations"))
                        .header(tokenName, tokenValue))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(3))
                .andExpect(jsonPath("$.items[0].code").value("ROOT"))
                .andExpect(jsonPath("$.items[0].children[0].code").value("DEV"))
                .andExpect(jsonPath("$.items[1].code").value("BEIJING"));

        this.mockMvc.perform(get(ApiVersion.path("mgt/organizations"))
                        .header(tokenName, tokenValue)
                        .param("code", "DEV"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items[0].code").value("ROOT"))
                .andExpect(jsonPath("$.items[0].children[0].code").value("DEV"));

        this.mockMvc.perform(get(ApiVersion.path("mgt/organizations"))
                        .header(tokenName, tokenValue)
                        .param("status", "inherit"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items[0].children[0].code").value("DEV"));

        this.mockMvc.perform(put(ApiVersion.path("mgt/organizations/" + childId))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "name", "开发部", "code", "DEV", "status", "disabled"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("disabled"))
                .andExpect(jsonPath("$.effectiveStatus").value("disabled"));

        this.mockMvc.perform(put(ApiVersion.path("mgt/organizations/order"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "orderedIds", java.util.List.of(secondRootId, rootId)))))
                .andExpect(status().isNoContent());

        MvcResult exported = this.mockMvc.perform(get(ApiVersion.path("mgt/organizations/export"))
                        .header(tokenName, tokenValue))
                .andExpect(status().isOk())
                .andReturn();
        String csv = exported.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(csv).contains("组织名称,组织编码,状态", "DEV", "停用");

        this.mockMvc.perform(post(ApiVersion.path("mgt/organizations/batch-delete"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "ids", java.util.List.of(rootId, secondRootId)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deleted").value(3));

        this.mockMvc.perform(get(ApiVersion.path("mgt/organizations"))
                        .header(tokenName, tokenValue))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(0));

        this.mockMvc.perform(post(ApiVersion.path("mgt/organizations"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "name", "非法状态", "code", "BAD", "status", "paused"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(WebErrorCodes.INVALID_REQUEST));
    }

    @Test
    void managesUsersWithFiltersOrganizationAndBatchActions() throws Exception {
        MvcResult login = this.mockMvc.perform(post(ApiVersion.path("auth/sessions"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(loginBody()))
                .andExpect(status().isCreated())
                .andReturn();
        Map<String, Object> session = session(login);
        String tokenName = (String) session.get("tokenName");
        String tokenValue = (String) session.get("tokenValue");

        MvcResult organization = this.mockMvc.perform(post(ApiVersion.path("mgt/organizations"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "name", "用户测试组织", "code", "USERS-ORG", "status", "normal"))))
                .andExpect(status().isCreated())
                .andReturn();
        long organizationId = this.jsonMapper
                .readTree(organization.getResponse().getContentAsString()).get("id").asLong();

        String userPassword = "manager-demo-password";
        MvcResult created = this.mockMvc.perform(post(ApiVersion.path("mgt/users"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "loginName", "managed-user",
                                "displayName", "托管用户",
                                "password", userPassword))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.loginName").value("managed-user"))
                .andExpect(jsonPath("$.source").value("backend"))
                .andReturn();
        long userId = this.jsonMapper.readTree(created.getResponse().getContentAsString())
                .get("id").asLong();

        OrganizationMemberEntity member = new OrganizationMemberEntity();
        member.setOrganizationId(organizationId);
        member.setAccountId(userId);
        this.organizationMembers.insert(member);

        this.mockMvc.perform(get(ApiVersion.path("mgt/users"))
                        .header(tokenName, tokenValue)
                        .param("name", "托管"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items[0].id").value(Long.toString(userId)))
                .andExpect(jsonPath("$.items[0].organizations[0]").value("用户测试组织"));

        this.mockMvc.perform(get(ApiVersion.path("mgt/users"))
                        .header(tokenName, tokenValue)
                        .param("organizationId", Long.toString(organizationId))
                        .param("departmentScope", "subtree"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1));

        this.mockMvc.perform(get(ApiVersion.path("mgt/users"))
                        .header(tokenName, tokenValue)
                        .param("source", "sync"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(0));

        this.mockMvc.perform(get(ApiVersion.path("mgt/users/" + userId))
                        .header(tokenName, tokenValue))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.loginName").value("managed-user"))
                .andExpect(jsonPath("$.organizations[0]").value("用户测试组织"))
                .andExpect(jsonPath("$.loginCount").value("0"));

        this.mockMvc.perform(post(ApiVersion.path("auth/sessions"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "loginName", "managed-user", "password", userPassword))))
                .andExpect(status().isCreated());

        this.mockMvc.perform(get(ApiVersion.path("mgt/users/" + userId))
                        .header(tokenName, tokenValue))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.loginCount").value("1"));

        this.mockMvc.perform(put(ApiVersion.path("mgt/users/" + userId))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "displayName", "托管用户改名"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").value("托管用户改名"));

        this.mockMvc.perform(put(ApiVersion.path("mgt/users/" + userId + "/password"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "password", "manager-demo-password-2"))))
                .andExpect(status().isNoContent());

        MvcResult exported = this.mockMvc.perform(get(ApiVersion.path("mgt/users/export"))
                        .header(tokenName, tokenValue)
                        .param("name", "托管"))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(exported.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .contains("用户ID,登录名,用户名称", "managed-user", "用户测试组织");

        this.mockMvc.perform(post(ApiVersion.path("mgt/users/logout-sessions"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "ids", java.util.List.of(userId)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accounts").value("1"));

        this.mockMvc.perform(delete(ApiVersion.path("mgt/users/" + userId))
                        .header(tokenName, tokenValue))
                .andExpect(status().isNoContent());

        this.mockMvc.perform(get(ApiVersion.path("mgt/users"))
                        .header(tokenName, tokenValue)
                        .param("name", "托管"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(0));

        this.mockMvc.perform(get(ApiVersion.path("mgt/users/recycle-bin"))
                        .header(tokenName, tokenValue))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items[0].id").value(Long.toString(userId)));

        this.mockMvc.perform(get(ApiVersion.path("mgt/users/" + userId))
                        .header(tokenName, tokenValue))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.loginName").value("managed-user"));

        this.mockMvc.perform(post(ApiVersion.path("mgt/users/" + userId + "/restore"))
                        .header(tokenName, tokenValue))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deleted").value("1"));

        this.mockMvc.perform(get(ApiVersion.path("mgt/users"))
                        .header(tokenName, tokenValue)
                        .param("name", "托管"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1));

        this.mockMvc.perform(delete(ApiVersion.path("mgt/users/" + userId))
                        .header(tokenName, tokenValue))
                .andExpect(status().isNoContent());

        this.mockMvc.perform(post(ApiVersion.path("mgt/users/" + userId + "/purge"))
                        .header(tokenName, tokenValue))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deleted").value("1"));

        this.mockMvc.perform(get(ApiVersion.path("mgt/users/recycle-bin"))
                        .header(tokenName, tokenValue))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(0));

        this.mockMvc.perform(delete(ApiVersion.path("mgt/organizations/" + organizationId))
                        .header(tokenName, tokenValue))
                .andExpect(status().isNoContent());
    }

    @Test
    void managesUserGroupsWithMembershipOrderingAndExport() throws Exception {
        MvcResult login = this.mockMvc.perform(post(ApiVersion.path("auth/sessions"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(loginBody()))
                .andExpect(status().isCreated())
                .andReturn();
        Map<String, Object> session = session(login);
        String tokenName = (String) session.get("tokenName");
        String tokenValue = (String) session.get("tokenValue");

        MvcResult first = this.mockMvc.perform(post(ApiVersion.path("mgt/user-groups"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "name", "项目攻坚组", "code", "GROUP-A", "status", "normal"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("GROUP-A"))
                .andReturn();
        long firstId = this.jsonMapper.readTree(first.getResponse().getContentAsString())
                .get("id").asLong();

        MvcResult second = this.mockMvc.perform(post(ApiVersion.path("mgt/user-groups"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "name", "停用组", "code", "GROUP-B", "status", "disabled"))))
                .andExpect(status().isCreated())
                .andReturn();
        long secondId = this.jsonMapper.readTree(second.getResponse().getContentAsString())
                .get("id").asLong();

        long memberId = this.accounts.findAccountByLoginName(LoginName.of("group-member"))
                .orElseGet(() -> this.accounts.createAccount(LoginName.of("group-member"), "群组成员"))
                .id();
        UserGroupMemberEntity membership = new UserGroupMemberEntity();
        membership.setGroupId(firstId);
        membership.setAccountId(memberId);
        this.userGroupMembers.insert(membership);

        this.mockMvc.perform(get(ApiVersion.path("mgt/user-groups"))
                        .header(tokenName, tokenValue))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(2))
                .andExpect(jsonPath("$.items[0].code").value("GROUP-A"))
                .andExpect(jsonPath("$.items[0].memberCount").value("1"))
                .andExpect(jsonPath("$.items[1].code").value("GROUP-B"));

        this.mockMvc.perform(get(ApiVersion.path("mgt/user-groups"))
                        .header(tokenName, tokenValue)
                        .param("status", "disabled"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items[0].code").value("GROUP-B"));

        this.mockMvc.perform(get(ApiVersion.path("mgt/user-groups/" + firstId))
                        .header(tokenName, tokenValue))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.memberCount").value("1"))
                .andExpect(jsonPath("$.members[0].loginName").value("group-member"));

        this.mockMvc.perform(put(ApiVersion.path("mgt/user-groups/order"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "orderedIds", java.util.List.of(secondId, firstId)))))
                .andExpect(status().isNoContent());

        MvcResult exported = this.mockMvc.perform(get(ApiVersion.path("mgt/user-groups/export"))
                        .header(tokenName, tokenValue))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(exported.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .contains("组名称,组编码,状态", "GROUP-A", "停用");

        this.mockMvc.perform(post(ApiVersion.path("mgt/user-groups/logout-sessions"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "ids", java.util.List.of(firstId)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accounts").value("1"));

        this.mockMvc.perform(post(ApiVersion.path("mgt/user-groups/batch-delete"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "ids", java.util.List.of(firstId, secondId)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deleted").value("2"));

        this.mockMvc.perform(get(ApiVersion.path("mgt/user-groups"))
                        .header(tokenName, tokenValue))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(0));
    }

    @Test
    void managesApplicationsWithFiltersStatusAndExport() throws Exception {
        MvcResult login = this.mockMvc.perform(post(ApiVersion.path("auth/sessions"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(loginBody()))
                .andExpect(status().isCreated())
                .andReturn();
        Map<String, Object> session = session(login);
        String tokenName = (String) session.get("tokenName");
        String tokenValue = (String) session.get("tokenValue");

        MvcResult created = this.mockMvc.perform(post(ApiVersion.path("mgt/applications"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(java.util.Map.ofEntries(
                                java.util.Map.entry("clientId", "test-app-1"),
                                java.util.Map.entry("name", "测试应用"),
                                java.util.Map.entry("intro", "控制台测试应用"),
                                java.util.Map.entry("secret", "app-secret-123456"),
                                java.util.Map.entry("homeUrl", "https://example.com"),
                                java.util.Map.entry("oneKeyLoginUrl", "/sso/auth?autoAuth=true"),
                                java.util.Map.entry("redirectUris", java.util.List.of(
                                        "https://example.com/callback", "http://127.0.0.1:*")),
                                java.util.Map.entry("status", "active"),
                                java.util.Map.entry("isPublic", true),
                                java.util.Map.entry("receivePush", true),
                                java.util.Map.entry("pushUrl", "https://example.com/push"),
                                java.util.Map.entry("pushLogout", true),
                                java.util.Map.entry("directTicket", false),
                                java.util.Map.entry("proxyCaptcha", false)))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.clientId").value("test-app-1"))
                .andExpect(jsonPath("$.status").value("active"))
                .andExpect(jsonPath("$.isPublic").value(true))
                .andExpect(jsonPath("$.redirectUris.length()").value(2))
                .andReturn();
        long applicationId = this.jsonMapper.readTree(created.getResponse().getContentAsString())
                .get("id").asLong();

        this.mockMvc.perform(get(ApiVersion.path("mgt/applications"))
                        .header(tokenName, tokenValue)
                        .param("clientId", "test-app"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items[0].name").value("测试应用"));

        this.mockMvc.perform(get(ApiVersion.path("mgt/applications"))
                        .header(tokenName, tokenValue)
                        .param("visibility", "private"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(0));

        this.mockMvc.perform(get(ApiVersion.path("mgt/applications/" + applicationId))
                        .header(tokenName, tokenValue))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.secretConfigured").value(true))
                .andExpect(jsonPath("$.redirectUris[1]").value("http://127.0.0.1:*"))
                .andExpect(jsonPath("$.pushUrl").value("https://example.com/push"))
                .andExpect(jsonPath("$.pushLogout").value(true));

        this.mockMvc.perform(put(ApiVersion.path("mgt/applications/" + applicationId + "/status"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of("status", "disabled"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("disabled"));

        this.mockMvc.perform(get(ApiVersion.path("mgt/applications"))
                        .header(tokenName, tokenValue)
                        .param("status", "disabled"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1));

        this.mockMvc.perform(put(ApiVersion.path("mgt/applications/" + applicationId))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "name", "测试应用改名",
                                "intro", "控制台测试应用",
                                "redirectUris", java.util.List.of("https://example.com/callback"),
                                "status", "active",
                                "isPublic", false,
                                "receivePush", false,
                                "pushLogout", false,
                                "directTicket", true,
                                "proxyCaptcha", true))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("测试应用改名"))
                .andExpect(jsonPath("$.isPublic").value(false));

        MvcResult accessOrganization = this.mockMvc.perform(post(ApiVersion.path("mgt/organizations"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "name", "访问控制组织", "code", "ACCESS-ORG", "status", "normal"))))
                .andExpect(status().isCreated())
                .andReturn();
        long accessOrganizationId = this.jsonMapper
                .readTree(accessOrganization.getResponse().getContentAsString()).get("id").asLong();

        MvcResult accessGroup = this.mockMvc.perform(post(ApiVersion.path("mgt/user-groups"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "name", "访问控制组", "code", "ACCESS-GRP", "status", "normal"))))
                .andExpect(status().isCreated())
                .andReturn();
        long accessGroupId = this.jsonMapper.readTree(accessGroup.getResponse().getContentAsString())
                .get("id").asLong();

        this.mockMvc.perform(put(ApiVersion.path("mgt/applications/" + applicationId + "/access"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "organizationIds", java.util.List.of(accessOrganizationId),
                                "userIds", java.util.List.of(this.accountId),
                                "groupIds", java.util.List.of(accessGroupId)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.organizations[0].name").value("访问控制组织"))
                .andExpect(jsonPath("$.users[0].secondary").value(LOGIN_NAME))
                .andExpect(jsonPath("$.groups[0].name").value("访问控制组"));

        this.mockMvc.perform(get(ApiVersion.path("mgt/applications/" + applicationId + "/access"))
                        .header(tokenName, tokenValue))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.organizations.length()").value(1))
                .andExpect(jsonPath("$.users.length()").value(1))
                .andExpect(jsonPath("$.groups.length()").value(1));

        this.mockMvc.perform(put(ApiVersion.path("mgt/applications/" + applicationId + "/access"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "organizationIds", java.util.List.of(999_999_999L)))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(WebErrorCodes.INVALID_REQUEST));

        MvcResult linked = this.mockMvc.perform(post(ApiVersion.path("mgt/applications"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "clientId", "test-app-2",
                                "name", "关联应用",
                                "secret", "app-secret-654321",
                                "redirectUris", java.util.List.of("https://linked.example.com/callback")))))
                .andExpect(status().isCreated())
                .andReturn();
        long linkedApplicationId = this.jsonMapper.readTree(linked.getResponse().getContentAsString())
                .get("id").asLong();

        this.mockMvc.perform(put(ApiVersion.path("mgt/applications/" + applicationId + "/links"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "applicationIds", java.util.List.of(linkedApplicationId)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].clientId").value("test-app-2"))
                .andExpect(jsonPath("$.items[0].name").value("关联应用"));

        this.mockMvc.perform(get(ApiVersion.path("mgt/applications/" + linkedApplicationId + "/links"))
                        .header(tokenName, tokenValue))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].clientId").value("test-app-1"));

        this.mockMvc.perform(put(ApiVersion.path("mgt/applications/" + applicationId + "/links"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "applicationIds", java.util.List.of(applicationId)))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(WebErrorCodes.INVALID_REQUEST));

        this.mockMvc.perform(put(ApiVersion.path("mgt/applications/" + applicationId + "/links"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "applicationIds", java.util.List.of(999_999_999L)))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(WebErrorCodes.INVALID_REQUEST));

        MvcResult exported = this.mockMvc.perform(get(ApiVersion.path("mgt/applications/export"))
                        .header(tokenName, tokenValue))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(exported.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .contains("应用ID,应用编号,应用名称", "test-app-1");

        this.mockMvc.perform(post(ApiVersion.path("mgt/applications/clear-cache"))
                        .header(tokenName, tokenValue))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cleared").value("0"));

        this.mockMvc.perform(post(ApiVersion.path("mgt/applications"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "clientId", "bad-app",
                                "name", "非法授权地址",
                                "secret", "app-secret-123456",
                                "redirectUris", java.util.List.of("https://example.com*")))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(WebErrorCodes.INVALID_REQUEST));

        this.mockMvc.perform(post(ApiVersion.path("mgt/applications/batch-delete"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "ids", java.util.List.of(applicationId)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deleted").value("1"));

        this.mockMvc.perform(get(ApiVersion.path("mgt/applications/" + linkedApplicationId + "/links"))
                        .header(tokenName, tokenValue))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(0));

        this.mockMvc.perform(post(ApiVersion.path("mgt/applications/batch-delete"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "ids", java.util.List.of(linkedApplicationId)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deleted").value("1"));

        this.mockMvc.perform(get(ApiVersion.path("mgt/applications"))
                        .header(tokenName, tokenValue))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(0));

        this.mockMvc.perform(delete(ApiVersion.path("mgt/organizations/" + accessOrganizationId))
                        .header(tokenName, tokenValue))
                .andExpect(status().isNoContent());
        this.mockMvc.perform(delete(ApiVersion.path("mgt/user-groups/" + accessGroupId))
                        .header(tokenName, tokenValue))
                .andExpect(status().isNoContent());
    }

    @Test
    void listsAuditLogsByCategoryAndSyncLogsByFilters() throws Exception {
        MvcResult login = this.mockMvc.perform(post(ApiVersion.path("auth/sessions"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(loginBody()))
                .andExpect(status().isCreated())
                .andReturn();
        Map<String, Object> session = session(login);
        String tokenName = (String) session.get("tokenName");
        String tokenValue = (String) session.get("tokenValue");

        this.mockMvc.perform(post(ApiVersion.path("auth/sessions"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "loginName", LOGIN_NAME, "password", "wrong password"))))
                .andExpect(status().isUnauthorized());

        this.mockMvc.perform(get(ApiVersion.path("mgt/logs/audit"))
                        .header(tokenName, tokenValue)
                        .param("category", "login")
                        .param("outcome", "failure"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].eventCode").value("LOGIN_FAILED"))
                .andExpect(jsonPath("$.items[0].outcome").value("FAILURE"))
                .andExpect(jsonPath("$.items[0].details.reason").exists())
                .andExpect(jsonPath("$.items[0].details.ip").value("127.0.0.1"));

        this.mockMvc.perform(get(ApiVersion.path("mgt/logs/audit"))
                        .header(tokenName, tokenValue)
                        .param("category", "login")
                        .param("outcome", "success"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].eventCode").value("LOGIN_SUCCEEDED"))
                .andExpect(jsonPath("$.items[0].targetId").value(Long.toString(this.accountId)))
                .andExpect(jsonPath("$.items[0].targetName").value("Manager"))
                .andExpect(jsonPath("$.items[0].details.method").value("password"))
                .andExpect(jsonPath("$.items[0].details.ip").value("127.0.0.1"));

        this.mockMvc.perform(get(ApiVersion.path("mgt/logs/audit"))
                        .header(tokenName, tokenValue)
                        .param("category", "security")
                        .param("keyword", "LOGIN_FAILED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].eventCode").value("LOGIN_FAILED"));

        this.mockMvc.perform(get(ApiVersion.path("mgt/logs/audit"))
                        .header(tokenName, tokenValue)
                        .param("category", "system")
                        .param("keyword", "LOGIN_SUCCEEDED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(0));

        this.mockMvc.perform(get(ApiVersion.path("mgt/logs/audit"))
                        .header(tokenName, tokenValue)
                        .param("category", "unknown"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(WebErrorCodes.INVALID_REQUEST));

        this.mockMvc.perform(get(ApiVersion.path("mgt/logs/audit"))
                        .header(tokenName, tokenValue)
                        .param("category", "login")
                        .param("outcome", "unknown"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(WebErrorCodes.INVALID_REQUEST));

        MvcResult auditExport = this.mockMvc.perform(get(ApiVersion.path("mgt/logs/audit/export"))
                        .header(tokenName, tokenValue)
                        .param("category", "login"))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(auditExport.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .contains("occurred_at,actor_id,actor_name,event_code", "LOGIN_SUCCEEDED", "LOGIN_FAILED");

        this.syncLogs.record("feishu", "manual", true, 321, "directory credentials verified");
        this.syncLogs.record("dingtalk", "manual", false, 654, "invalid corp secret");

        this.mockMvc.perform(get(ApiVersion.path("mgt/logs/sync"))
                        .header(tokenName, tokenValue)
                        .param("provider", "feishu")
                        .param("status", "success"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items[0].provider").value("feishu"))
                .andExpect(jsonPath("$.items[0].triggerType").value("manual"))
                .andExpect(jsonPath("$.items[0].scanned").value(0))
                .andExpect(jsonPath("$.items[0].durationMs").value(321))
                .andExpect(jsonPath("$.items[0].message").value("directory credentials verified"));

        this.mockMvc.perform(get(ApiVersion.path("mgt/logs/sync"))
                        .header(tokenName, tokenValue)
                        .param("provider", "dingtalk")
                        .param("status", "failure"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items[0].message").value("invalid corp secret"));

        this.mockMvc.perform(get(ApiVersion.path("mgt/logs/sync"))
                        .header(tokenName, tokenValue)
                        .param("status", "unknown"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(WebErrorCodes.INVALID_REQUEST));

        this.mockMvc.perform(get(ApiVersion.path("mgt/logs/sync"))
                        .header(tokenName, tokenValue)
                        .param("from", "2026-02-02")
                        .param("to", "2026-02-01"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(WebErrorCodes.INVALID_REQUEST));

        MvcResult syncExport = this.mockMvc.perform(get(ApiVersion.path("mgt/logs/sync/export"))
                        .header(tokenName, tokenValue))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(syncExport.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .contains("occurred_at,provider,trigger,status", "directory credentials verified");
    }

    @Test
    void managesOpenAppSettingsAuthorizationsAndProtocolAudit() throws Exception {
        MvcResult login = this.mockMvc.perform(post(ApiVersion.path("auth/sessions"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(loginBody()))
                .andExpect(status().isCreated())
                .andReturn();
        Map<String, Object> session = session(login);
        String tokenName = (String) session.get("tokenName");
        String tokenValue = (String) session.get("tokenValue");

        this.mockMvc.perform(get(ApiVersion.path("mgt/open-platform/settings"))
                        .header(tokenName, tokenValue))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.showInPlatformCenter").value(true))
                .andExpect(jsonPath("$.applicationQuota").value(20))
                .andExpect(jsonPath("$.reviewPolicy").value("manual"))
                .andExpect(jsonPath("$.refreshTokenStrategy").value("reuse"))
                .andExpect(jsonPath("$.accessTokenTtlSeconds").value(7200))
                .andExpect(jsonPath("$.refreshTokenTtlSeconds").value(2592000));

        this.mockMvc.perform(put(ApiVersion.path("mgt/open-platform/settings"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.ofEntries(
                                Map.entry("showInPlatformCenter", false),
                                Map.entry("applicationQuota", 30),
                                Map.entry("qualificationRequired", false),
                                Map.entry("qualificationPrompt", "请描述业务与资质"),
                                Map.entry("reviewPolicy", "auto_approve"),
                                Map.entry("rejectionMessage", "材料不完整"),
                                Map.entry("refreshTokenStrategy", "rotate"),
                                Map.entry("accessTokenTtlSeconds", 3600),
                                Map.entry("refreshTokenTtlSeconds", 86400),
                                Map.entry("clientTokenTtlSeconds", 3600),
                                Map.entry("lowerClientTokenTtlSeconds", 3600)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.showInPlatformCenter").value(false))
                .andExpect(jsonPath("$.applicationQuota").value(30))
                .andExpect(jsonPath("$.reviewPolicy").value("auto_approve"))
                .andExpect(jsonPath("$.refreshTokenStrategy").value("rotate"))
                .andExpect(jsonPath("$.qualificationPrompt").value("请描述业务与资质"));

        this.mockMvc.perform(get(ApiVersion.path("mgt/open-platform/settings"))
                        .header(tokenName, tokenValue))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applicationQuota").value(30))
                .andExpect(jsonPath("$.refreshTokenTtlSeconds").value(86400));

        this.mockMvc.perform(put(ApiVersion.path("mgt/open-platform/settings"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.ofEntries(
                                Map.entry("showInPlatformCenter", true),
                                Map.entry("applicationQuota", 0),
                                Map.entry("qualificationRequired", true),
                                Map.entry("qualificationPrompt", ""),
                                Map.entry("reviewPolicy", "manual"),
                                Map.entry("rejectionMessage", ""),
                                Map.entry("refreshTokenStrategy", "reuse"),
                                Map.entry("accessTokenTtlSeconds", 7200),
                                Map.entry("refreshTokenTtlSeconds", 2592000),
                                Map.entry("clientTokenTtlSeconds", 7200),
                                Map.entry("lowerClientTokenTtlSeconds", 7200)))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(WebErrorCodes.INVALID_REQUEST));

        this.mockMvc.perform(put(ApiVersion.path("mgt/open-platform/settings"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.ofEntries(
                                Map.entry("showInPlatformCenter", true),
                                Map.entry("applicationQuota", 20),
                                Map.entry("qualificationRequired", true),
                                Map.entry("qualificationPrompt", ""),
                                Map.entry("reviewPolicy", "unknown"),
                                Map.entry("rejectionMessage", ""),
                                Map.entry("refreshTokenStrategy", "reuse"),
                                Map.entry("accessTokenTtlSeconds", 7200),
                                Map.entry("refreshTokenTtlSeconds", 2592000),
                                Map.entry("clientTokenTtlSeconds", 7200),
                                Map.entry("lowerClientTokenTtlSeconds", 7200)))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(WebErrorCodes.INVALID_REQUEST));

        MvcResult created = this.mockMvc.perform(post(ApiVersion.path("mgt/applications"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "clientId", "open-platform-app",
                                "name", "开放平台应用",
                                "secret", "app-secret-123456",
                                "redirectUris", java.util.List.of("https://example.com/callback")))))
                .andExpect(status().isCreated())
                .andReturn();
        long applicationId = this.jsonMapper.readTree(created.getResponse().getContentAsString())
                .get("id").asLong();

        insertAuthorization("test-auth-1", applicationId);

        this.mockMvc.perform(get(ApiVersion.path("mgt/open-platform/authorizations"))
                        .header(tokenName, tokenValue)
                        .param("applicationId", Long.toString(applicationId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items[0].id").value("test-auth-1"))
                .andExpect(jsonPath("$.items[0].applicationName").value("开放平台应用"))
                .andExpect(jsonPath("$.items[0].clientCode").value("open-platform-app"))
                .andExpect(jsonPath("$.items[0].principalId").value(Long.toString(this.accountId)))
                .andExpect(jsonPath("$.items[0].principalName").value("Manager"))
                .andExpect(jsonPath("$.items[0].grantType").value("authorization_code"))
                .andExpect(jsonPath("$.items[0].scopes.length()").value(2))
                .andExpect(jsonPath("$.items[0].status").value("active"));

        this.mockMvc.perform(get(ApiVersion.path("mgt/open-platform/authorizations"))
                        .header(tokenName, tokenValue)
                        .param("keyword", "Manager"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1));

        this.mockMvc.perform(get(ApiVersion.path("mgt/open-platform/authorizations"))
                        .header(tokenName, tokenValue)
                        .param("grantType", "password"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(WebErrorCodes.INVALID_REQUEST));

        MvcResult authorizationExport = this.mockMvc.perform(
                        get(ApiVersion.path("mgt/open-platform/authorizations/export"))
                                .header(tokenName, tokenValue)
                                .param("applicationId", Long.toString(applicationId)))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(authorizationExport.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .contains("application_name", "test-auth-1", "authorization_code");

        this.mockMvc.perform(post(ApiVersion.path("mgt/open-platform/authorizations/revoke"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "ids", java.util.List.of("test-auth-1")))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.revoked").value(1));

        this.mockMvc.perform(get(ApiVersion.path("mgt/open-platform/authorizations"))
                        .header(tokenName, tokenValue)
                        .param("applicationId", Long.toString(applicationId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(0));

        this.auditRecorder.record("TOKEN_ISSUED", AuditOutcome.SUCCESS, "application",
                "open-platform-app", Map.of("detail", "authorization_code"));

        this.mockMvc.perform(get(ApiVersion.path("mgt/logs/audit"))
                        .header(tokenName, tokenValue)
                        .param("category", "protocol"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].eventCode").value("TOKEN_ISSUED"))
                .andExpect(jsonPath("$.items[0].targetType").value("application"))
                .andExpect(jsonPath("$.items[0].details.detail").value("authorization_code"));

        this.mockMvc.perform(post(ApiVersion.path("mgt/applications/batch-delete"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "ids", java.util.List.of(applicationId)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deleted").value("1"));
    }

    @Test
    void listsThirdPartyBindingsAndExternalAuthorizations() throws Exception {
        MvcResult login = this.mockMvc.perform(post(ApiVersion.path("auth/sessions"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(loginBody()))
                .andExpect(status().isCreated())
                .andReturn();
        Map<String, Object> session = session(login);
        String tokenName = (String) session.get("tokenName");
        String tokenValue = (String) session.get("tokenValue");

        insertBinding(8993000000000000001L, "feishu", "fs_union_manager");

        this.mockMvc.perform(get(ApiVersion.path("mgt/integrations/bindings"))
                        .header(tokenName, tokenValue)
                        .param("keyword", "manager"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items[0].accountId").value(Long.toString(this.accountId)))
                .andExpect(jsonPath("$.items[0].loginName").value(LOGIN_NAME))
                .andExpect(jsonPath("$.items[0].displayName").value("Manager"))
                .andExpect(jsonPath("$.items[0].provider").value("feishu"))
                .andExpect(jsonPath("$.items[0].externalId").value("fs_union_manager"));

        this.mockMvc.perform(get(ApiVersion.path("mgt/integrations/bindings"))
                        .header(tokenName, tokenValue)
                        .param("provider", "dingtalk"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(0));

        this.mockMvc.perform(get(ApiVersion.path("mgt/integrations/bindings"))
                        .header(tokenName, tokenValue)
                        .param("provider", "FEISHU"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(WebErrorCodes.INVALID_REQUEST));

        this.mockMvc.perform(get(ApiVersion.path("mgt/integrations/bindings"))
                        .header(tokenName, tokenValue)
                        .param("from", "2026-02-02")
                        .param("to", "2026-02-01"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(WebErrorCodes.INVALID_REQUEST));

        MvcResult bindingExport = this.mockMvc.perform(
                        get(ApiVersion.path("mgt/integrations/bindings/export"))
                                .header(tokenName, tokenValue))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(bindingExport.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .contains("login_name,display_name,provider,external_id", "fs_union_manager");

        this.auditRecorder.record("LOGIN_SUCCEEDED", AuditOutcome.SUCCESS, "account",
                Long.toString(this.accountId),
                Map.of("method", "external", "provider", "feishu"));
        this.auditRecorder.record("LOGIN_FAILED", AuditOutcome.FAILURE, "subject",
                "unlinked-subject-hash",
                Map.of("method", "external", "provider", "dingtalk", "reason", "UNLINKED"));

        this.mockMvc.perform(get(ApiVersion.path("mgt/integrations/authorizations"))
                        .header(tokenName, tokenValue)
                        .param("provider", "feishu")
                        .param("outcome", "success"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items[0].accountId").value(Long.toString(this.accountId)))
                .andExpect(jsonPath("$.items[0].accountName").value("Manager"))
                .andExpect(jsonPath("$.items[0].provider").value("feishu"))
                .andExpect(jsonPath("$.items[0].outcome").value("SUCCESS"));

        this.mockMvc.perform(get(ApiVersion.path("mgt/integrations/authorizations"))
                        .header(tokenName, tokenValue)
                        .param("provider", "dingtalk")
                        .param("outcome", "failure"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items[0].accountId").doesNotExist())
                .andExpect(jsonPath("$.items[0].accountName").doesNotExist())
                .andExpect(jsonPath("$.items[0].reason").value("UNLINKED"));

        this.mockMvc.perform(get(ApiVersion.path("mgt/integrations/authorizations"))
                        .header(tokenName, tokenValue)
                        .param("outcome", "unknown"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(WebErrorCodes.INVALID_REQUEST));

        MvcResult authorizationExport = this.mockMvc.perform(
                        get(ApiVersion.path("mgt/integrations/authorizations/export"))
                                .header(tokenName, tokenValue)
                                .param("provider", "feishu"))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(authorizationExport.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .contains("account_name,provider,outcome,reason,client_ip", "Manager");

        deleteBinding(8993000000000000001L);
    }

    @Test
    void managesVerificationSecuritySettings() throws Exception {
        MvcResult login = this.mockMvc.perform(post(ApiVersion.path("auth/sessions"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(loginBody()))
                .andExpect(status().isCreated())
                .andReturn();
        Map<String, Object> session = session(login);
        String tokenName = (String) session.get("tokenName");
        String tokenValue = (String) session.get("tokenValue");

        this.mockMvc.perform(get(ApiVersion.path("mgt/verification/security-settings"))
                        .header(tokenName, tokenValue))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ipDailyLimit").value(100))
                .andExpect(jsonPath("$.smsDailyLimit").value(50))
                .andExpect(jsonPath("$.emailDailyLimit").value(50))
                .andExpect(jsonPath("$.sendIntervalSeconds").value(60))
                .andExpect(jsonPath("$.codeTtlSeconds").value(300))
                .andExpect(jsonPath("$.maxAttempts").value(5));

        this.mockMvc.perform(put(ApiVersion.path("mgt/verification/security-settings"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "ipDailyLimit", 80,
                                "smsDailyLimit", 40,
                                "emailDailyLimit", 30,
                                "sendIntervalSeconds", 30,
                                "codeTtlSeconds", 600,
                                "maxAttempts", 3))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ipDailyLimit").value(80))
                .andExpect(jsonPath("$.sendIntervalSeconds").value(30))
                .andExpect(jsonPath("$.codeTtlSeconds").value(600))
                .andExpect(jsonPath("$.maxAttempts").value(3));

        this.mockMvc.perform(get(ApiVersion.path("mgt/verification/security-settings"))
                        .header(tokenName, tokenValue))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.smsDailyLimit").value(40))
                .andExpect(jsonPath("$.emailDailyLimit").value(30));

        this.mockMvc.perform(put(ApiVersion.path("mgt/verification/security-settings"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "ipDailyLimit", 100,
                                "smsDailyLimit", 50,
                                "emailDailyLimit", 50,
                                "sendIntervalSeconds", 60,
                                "codeTtlSeconds", 300,
                                "maxAttempts", 0))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(WebErrorCodes.INVALID_REQUEST));

        this.mockMvc.perform(put(ApiVersion.path("mgt/verification/security-settings"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "ipDailyLimit", 100,
                                "smsDailyLimit", 50,
                                "emailDailyLimit", 50,
                                "sendIntervalSeconds", 60,
                                "codeTtlSeconds", 10,
                                "maxAttempts", 5))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(WebErrorCodes.INVALID_REQUEST));
    }

    @Test
    void managesVerificationChannelSettings() throws Exception {
        MvcResult login = this.mockMvc.perform(post(ApiVersion.path("auth/sessions"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(loginBody()))
                .andExpect(status().isCreated())
                .andReturn();
        Map<String, Object> session = session(login);
        String tokenName = (String) session.get("tokenName");
        String tokenValue = (String) session.get("tokenValue");

        this.mockMvc.perform(get(ApiVersion.path("mgt/verification/channels/sms"))
                        .header(tokenName, tokenValue))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.channel").value("sms"))
                .andExpect(jsonPath("$.provider").value("aliyun"))
                .andExpect(jsonPath("$.providers.length()").value(2))
                .andExpect(jsonPath("$.providers[0].provider").value("aliyun"))
                .andExpect(jsonPath("$.providers[0].configured").value(false))
                .andExpect(jsonPath("$.providers[1].provider").value("tencent"));

        this.mockMvc.perform(put(ApiVersion.path("mgt/verification/channels/sms/selection"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of("provider", "aliyun"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.provider").value("aliyun"));

        MvcResult savedProvider = this.mockMvc.perform(
                        put(ApiVersion.path("mgt/verification/channels/sms/providers/aliyun"))
                                .header(tokenName, tokenValue)
                                .contentType(MediaType.APPLICATION_JSON)
                                .characterEncoding(StandardCharsets.UTF_8)
                                .content(this.jsonMapper.writeValueAsString(Map.of(
                                        "config", Map.of("signature", "凉云", "templateCode", "SMS_123"),
                                        "secrets", Map.of("accessKeyId", "ak-value",
                                                "accessKeySecret", "sk-value")))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.provider").value("aliyun"))
                .andExpect(jsonPath("$.configured").value(true))
                .andExpect(jsonPath("$.hasSecret").value(true))
                .andExpect(jsonPath("$.config.signature").value("凉云"))
                .andReturn();
        assertThat(savedProvider.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .doesNotContain("ak-value")
                .doesNotContain("sk-value");

        this.mockMvc.perform(put(ApiVersion.path("mgt/verification/channels/sms/providers/tencent"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "config", Map.of("signature", "凉云")))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(WebErrorCodes.INVALID_REQUEST));

        this.mockMvc.perform(put(ApiVersion.path("mgt/verification/channels/sms/selection"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of("provider", "other"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(WebErrorCodes.INVALID_REQUEST));

        this.mockMvc.perform(post(
                        ApiVersion.path("mgt/verification/channels/sms/providers/aliyun/test"))
                        .header(tokenName, tokenValue))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ok").value(true));

        this.mockMvc.perform(get(ApiVersion.path("mgt/verification/channels/email"))
                        .header(tokenName, tokenValue))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.providers.length()").value(3))
                .andExpect(jsonPath("$.providers[0].provider").value("smtp"))
                .andExpect(jsonPath("$.providers[2].provider").value("ses"));

        this.mockMvc.perform(put(ApiVersion.path("mgt/verification/channels/email/providers/ses"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "config", Map.of("region", "ap-guangzhou",
                                        "fromAddress", "noreply@example.com", "templateId", "42"),
                                "secrets", Map.of("secretId", "sid-value", "secretKey", "skey-value")))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.configured").value(true))
                .andExpect(jsonPath("$.config.fromAddress").value("noreply@example.com"));

        this.mockMvc.perform(post(
                        ApiVersion.path("mgt/verification/channels/email/providers/ses/test"))
                        .header(tokenName, tokenValue))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ok").value(true));

        this.mockMvc.perform(get(ApiVersion.path("mgt/verification/channels/wechat"))
                        .header(tokenName, tokenValue))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(WebErrorCodes.INVALID_REQUEST));
    }

    @Test
    void managesVerificationRecordsAndTemplates() throws Exception {
        MvcResult login = this.mockMvc.perform(post(ApiVersion.path("auth/sessions"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(loginBody()))
                .andExpect(status().isCreated())
                .andReturn();
        Map<String, Object> session = session(login);
        String tokenName = (String) session.get("tokenName");
        String tokenValue = (String) session.get("tokenValue");

        insertVerificationRecord(8996000000000000001L, "sms", "tencent", "sms_login",
                "13800000001", "246810", "verified", 2, "203.0.113.10");
        insertVerificationRecord(8996000000000000002L, "email", "local", "email_login",
                "demo@example.com", "135790", "sent", 0, "198.51.100.20");

        this.mockMvc.perform(get(ApiVersion.path("mgt/verification/records"))
                        .header(tokenName, tokenValue)
                        .param("code", "246810"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items[0].recipient").value("13800000001"))
                .andExpect(jsonPath("$.items[0].code").value("246810"))
                .andExpect(jsonPath("$.items[0].sendProvider").value("tencent"))
                .andExpect(jsonPath("$.items[0].status").value("verified"))
                .andExpect(jsonPath("$.items[0].attempts").value(2));

        this.mockMvc.perform(get(ApiVersion.path("mgt/verification/records"))
                        .header(tokenName, tokenValue)
                        .param("status", "sent"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items[0].business").value("email_login"));

        this.mockMvc.perform(get(ApiVersion.path("mgt/verification/records"))
                        .header(tokenName, tokenValue)
                        .param("status", "unknown"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(WebErrorCodes.INVALID_REQUEST));

        this.mockMvc.perform(get(ApiVersion.path("mgt/verification/records"))
                        .header(tokenName, tokenValue)
                        .param("id", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(WebErrorCodes.INVALID_REQUEST));

        MvcResult exportedRecords = this.mockMvc.perform(get(ApiVersion.path("mgt/verification/records/export"))
                        .header(tokenName, tokenValue))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(exportedRecords.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .contains("send_provider", "246810", "sms_login");

        this.mockMvc.perform(post(ApiVersion.path("mgt/verification/records/delete"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "ids", java.util.List.of("8996000000000000001", "8996000000000000002")))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deleted").value(2));

        this.mockMvc.perform(get(ApiVersion.path("mgt/verification/templates"))
                        .header(tokenName, tokenValue))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(10))
                .andExpect(jsonPath("$[0].business").value("sms_login"))
                .andExpect(jsonPath("$[0].body").value("您的验证码为：{{code}}，{{expireMinutes}} 分钟内有效。"))
                .andExpect(jsonPath("$[5].business").value("email_login"));

        this.mockMvc.perform(put(ApiVersion.path("mgt/verification/templates/email_login"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "subject", "测试主题",
                                "body", "<p>验证码 {{code}}</p>"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subject").value("测试主题"))
                .andExpect(jsonPath("$.body").value("<p>验证码 {{code}}</p>"));

        this.mockMvc.perform(put(ApiVersion.path("mgt/verification/templates/fax"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of("body", "x"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(WebErrorCodes.INVALID_REQUEST));

        this.mockMvc.perform(put(ApiVersion.path("mgt/verification/templates/email_login"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "subject", "",
                                "body", "<p>x</p>"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(WebErrorCodes.INVALID_REQUEST));
    }

    @Test
    void managesSyncEndpointSettings() throws Exception {
        MvcResult login = this.mockMvc.perform(post(ApiVersion.path("auth/sessions"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(loginBody()))
                .andExpect(status().isCreated())
                .andReturn();
        Map<String, Object> session = session(login);
        String tokenName = (String) session.get("tokenName");
        String tokenValue = (String) session.get("tokenValue");

        this.mockMvc.perform(get(ApiVersion.path("mgt/sync/inbound/settings"))
                        .header(tokenName, tokenValue))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(true))
                .andExpect(jsonPath("$.allowedIps.length()").value(0))
                .andExpect(jsonPath("$.decryptEnabled").value(true))
                .andExpect(jsonPath("$.hasSm4Key").value(false))
                .andExpect(jsonPath("$.timeSkewSeconds").value(900));

        MvcResult savedInbound = this.mockMvc.perform(
                        put(ApiVersion.path("mgt/sync/inbound/settings"))
                                .header(tokenName, tokenValue)
                                .contentType(MediaType.APPLICATION_JSON)
                                .characterEncoding(StandardCharsets.UTF_8)
                                .content(this.jsonMapper.writeValueAsString(Map.of(
                                        "enabled", true,
                                        "allowedIps", java.util.List.of("127.0.0.1", "117.72.44.110"),
                                        "decryptEnabled", true,
                                        "sm4Key", "AbCd1234EfGh5678",
                                        "signKey", "inbound-sign-key",
                                        "timeSkewSeconds", 900))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.allowedIps.length()").value(2))
                .andExpect(jsonPath("$.hasSm4Key").value(true))
                .andExpect(jsonPath("$.hasSignKey").value(true))
                .andReturn();
        assertThat(savedInbound.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .doesNotContain("AbCd1234EfGh5678")
                .doesNotContain("inbound-sign-key");

        this.mockMvc.perform(put(ApiVersion.path("mgt/sync/inbound/settings"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "enabled", true,
                                "allowedIps", java.util.List.of("not-an-ip"),
                                "decryptEnabled", true,
                                "timeSkewSeconds", 900))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(WebErrorCodes.INVALID_REQUEST));

        this.mockMvc.perform(put(ApiVersion.path("mgt/sync/inbound/settings"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "enabled", true,
                                "allowedIps", java.util.List.of(),
                                "decryptEnabled", true,
                                "sm4Key", "short",
                                "timeSkewSeconds", 900))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(WebErrorCodes.INVALID_REQUEST));

        this.mockMvc.perform(get(ApiVersion.path("mgt/sync/outbound/settings"))
                        .header(tokenName, tokenValue))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(false))
                .andExpect(jsonPath("$.encryptEnabled").value(true))
                .andExpect(jsonPath("$.asyncUrls.length()").value(0));

        this.mockMvc.perform(put(ApiVersion.path("mgt/sync/outbound/settings"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "enabled", false,
                                "syncUrl", "http://localhost:9012",
                                "asyncUrls", java.util.List.of("http://localhost:9013"),
                                "encryptEnabled", true,
                                "sm4Key", "ZzYy1122XxWw3344",
                                "signKey", "outbound-sign-key"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.syncUrl").value("http://localhost:9012"))
                .andExpect(jsonPath("$.asyncUrls.length()").value(1))
                .andExpect(jsonPath("$.hasSm4Key").value(true));

        this.mockMvc.perform(put(ApiVersion.path("mgt/sync/outbound/settings"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "enabled", false,
                                "syncUrl", "ftp://invalid",
                                "asyncUrls", java.util.List.of(),
                                "encryptEnabled", true))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(WebErrorCodes.INVALID_REQUEST));
    }

    @Test
    void managesSystemParameters() throws Exception {
        MvcResult login = this.mockMvc.perform(post(ApiVersion.path("auth/sessions"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(loginBody()))
                .andExpect(status().isCreated())
                .andReturn();
        Map<String, Object> session = session(login);
        String tokenName = (String) session.get("tokenName");
        String tokenValue = (String) session.get("tokenValue");

        this.mockMvc.perform(get(ApiVersion.path("mgt/system/parameters/global"))
                        .header(tokenName, tokenValue))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recoverPasswordEnabled").value(true))
                .andExpect(jsonPath("$.passwordLoginEnabled").value(true))
                .andExpect(jsonPath("$.phoneLoginEnabled").value(true))
                .andExpect(jsonPath("$.emailLoginEnabled").value(true));

        this.mockMvc.perform(put(ApiVersion.path("mgt/system/parameters/global"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "recoverPasswordEnabled", false,
                                "passwordLoginEnabled", true,
                                "phoneLoginEnabled", false,
                                "emailLoginEnabled", true))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recoverPasswordEnabled").value(false))
                .andExpect(jsonPath("$.phoneLoginEnabled").value(false));

        this.mockMvc.perform(get(ApiVersion.path("mgt/system/parameters/session"))
                        .header(tokenName, tokenValue))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sessionValidityPreset").value("30d"))
                .andExpect(jsonPath("$.sessionValiditySeconds").value(2592000))
                .andExpect(jsonPath("$.activeTimeoutEnabled").value(false))
                .andExpect(jsonPath("$.maxLoginCount").value(60))
                .andExpect(jsonPath("$.lockoutWindowHours").value(1))
                .andExpect(jsonPath("$.lockoutMaxAttempts").value(20));

        this.mockMvc.perform(put(ApiVersion.path("mgt/system/parameters/session"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "sessionValidityPreset", "custom",
                                "sessionValiditySeconds", 7200,
                                "activeTimeoutEnabled", true,
                                "activeTimeoutPreset", "1h",
                                "activeTimeoutSeconds", 3600,
                                "maxLoginCount", 5,
                                "lockoutWindowHours", 2,
                                "lockoutMaxAttempts", 10))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sessionValidityPreset").value("custom"))
                .andExpect(jsonPath("$.sessionValiditySeconds").value(7200))
                .andExpect(jsonPath("$.activeTimeoutEnabled").value(true))
                .andExpect(jsonPath("$.maxLoginCount").value(5));

        this.mockMvc.perform(put(ApiVersion.path("mgt/system/parameters/session"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "sessionValidityPreset", "unknown",
                                "activeTimeoutEnabled", false,
                                "maxLoginCount", 5,
                                "lockoutWindowHours", 2,
                                "lockoutMaxAttempts", 10))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(WebErrorCodes.INVALID_REQUEST));

        this.mockMvc.perform(get(ApiVersion.path("mgt/system/parameters/password"))
                        .header(tokenName, tokenValue))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.minLength").value(6))
                .andExpect(jsonPath("$.maxLength").value(30))
                .andExpect(jsonPath("$.requireSpecial").value(false))
                .andExpect(jsonPath("$.minClasses").value(2))
                .andExpect(jsonPath("$.expiryDays").value(180))
                .andExpect(jsonPath("$.remindDays").value(7))
                .andExpect(jsonPath("$.hashIterations").value(100000));

        this.mockMvc.perform(put(ApiVersion.path("mgt/system/parameters/password"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.ofEntries(
                                Map.entry("minLength", 8),
                                Map.entry("maxLength", 64),
                                Map.entry("requireDigit", true),
                                Map.entry("requireLetter", true),
                                Map.entry("requireSpecial", true),
                                Map.entry("minClasses", 3),
                                Map.entry("expiryDays", 90),
                                Map.entry("remindDays", 14),
                                Map.entry("storePlaintext", false),
                                Map.entry("hashIterations", 200000)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requireSpecial").value(true))
                .andExpect(jsonPath("$.storePlaintext").value(false))
                .andExpect(jsonPath("$.hashIterations").value(200000));

        this.mockMvc.perform(put(ApiVersion.path("mgt/system/parameters/password"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.ofEntries(
                                Map.entry("minLength", 32),
                                Map.entry("maxLength", 8),
                                Map.entry("requireDigit", true),
                                Map.entry("requireLetter", true),
                                Map.entry("requireSpecial", false),
                                Map.entry("minClasses", 2),
                                Map.entry("expiryDays", 90),
                                Map.entry("remindDays", 14),
                                Map.entry("storePlaintext", false),
                                Map.entry("hashIterations", 200000)))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(WebErrorCodes.INVALID_REQUEST));

        this.mockMvc.perform(get(ApiVersion.path("mgt/system/captcha"))
                        .header(tokenName, tokenValue))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.adminLogin").value(true))
                .andExpect(jsonPath("$.changeEmail").value(true));

        this.mockMvc.perform(put(ApiVersion.path("mgt/system/captcha"))
                        .header(tokenName, tokenValue)
                        .contentType(MediaType.APPLICATION_JSON)
                        .characterEncoding(StandardCharsets.UTF_8)
                        .content(this.jsonMapper.writeValueAsString(Map.ofEntries(
                                Map.entry("adminLogin", true),
                                Map.entry("passwordLogin", true),
                                Map.entry("phoneLogin", true),
                                Map.entry("emailLogin", false),
                                Map.entry("recoverPassword", true),
                                Map.entry("bindPhone", true),
                                Map.entry("securityVerify", true),
                                Map.entry("changePhone", true),
                                Map.entry("changeEmail", true)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.emailLogin").value(false));
    }

    private void insertVerificationRecord(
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

    private void insertBinding(long id, String provider, String externalId) throws Exception {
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

    private void deleteBinding(long id) throws Exception {
        try (Connection connection = this.dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "DELETE FROM brainid_identity_bindings WHERE id = ?")) {
            statement.setLong(1, id);
            statement.executeUpdate();
        }
    }

    private void insertAuthorization(String id, long applicationId) throws Exception {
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

    @SuppressWarnings("unchecked")
    private Map<String, Object> session(MvcResult result) throws Exception {
        Map<String, Object> body = this.jsonMapper.readValue(result.getResponse().getContentAsByteArray(), Map.class);
        return (Map<String, Object>) body.get("session");
    }

    private String loginBody() throws Exception {
        return this.jsonMapper.writeValueAsString(Map.of("loginName", LOGIN_NAME, "password", PASSWORD));
    }

}