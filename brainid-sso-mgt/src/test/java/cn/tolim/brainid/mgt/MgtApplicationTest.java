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
import java.util.Map;

import cn.dev33.satoken.filter.SaTokenContextFilterForJakartaServlet;
import cn.tolim.brainid.communal.core.contract.ApiVersion;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.communal.test.db.TestPostgres;
import cn.tolim.brainid.communal.test.redis.TestRedis;
import cn.tolim.brainid.communal.web.error.WebErrorCodes;
import cn.tolim.brainid.communal.web.filter.RequestContextFilter;
import cn.tolim.brainid.communal.web.routing.ApiPrefixFilter;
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

    @SuppressWarnings("unchecked")
    private Map<String, Object> session(MvcResult result) throws Exception {
        Map<String, Object> body = this.jsonMapper.readValue(result.getResponse().getContentAsByteArray(), Map.class);
        return (Map<String, Object>) body.get("session");
    }

    private String loginBody() throws Exception {
        return this.jsonMapper.writeValueAsString(Map.of("loginName", LOGIN_NAME, "password", PASSWORD));
    }

}