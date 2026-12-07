package cn.tolim.brainid;

import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.protocol.oauth20.provider.endpoint.AuthorizationEndpoint;
import cn.tolim.brainid.communal.protocol.oauth20.provider.endpoint.TokenEndpoint;
import com.jayway.jsonpath.JsonPath;
import org.springframework.beans.factory.annotation.Qualifier;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationContext;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = Application.class)
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
@AutoConfigureMockMvc
@EnabledIf("externalDatabaseConfigured")
@Tag("database")
class ApplicationTest {

    private static final String TEST_ISSUER = "http://localhost:9000";
    private static final String SIGN_PATH = ApiVersion.PREFIX + "/sign";
    private static final String JWT_SECRET =
            "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";
    private static final String JWT_REFRESH_SECRET =
            "abcdef0123456789abcdef0123456789abcdef0123456789abcdef0123456789";

    @Container
    static final GenericContainer<?> REDIS =
            new GenericContainer<>(DockerImageName.parse("redis:8-alpine"))
                    .withExposedPorts(6379);

    @Autowired
    private ApplicationContext applicationContext;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    @Qualifier("passwordEncoder")
    private PasswordEncoder passwordEncoder;

    @Autowired
    @Qualifier("passwordReciprocal")
    private PasswordEncoder reciprocalEncoder;

    @DynamicPropertySource
    static void registerEnvironment(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url",
                () -> requiredSetting("BRAINID_TEST_DATABASE_URL", "brainid.test.database.url"));
        registry.add("spring.datasource.username",
                () -> requiredSetting("BRAINID_TEST_DATABASE_USERNAME",
                        "brainid.test.database.username"));
        registry.add("spring.datasource.password",
                () -> requiredSetting("BRAINID_TEST_DATABASE_PASSWORD",
                        "brainid.test.database.password"));
        registry.add("brainid.server.persistence", () -> 2);
        registry.add("spring.redis.host", REDIS::getHost);
        registry.add("spring.redis.port", () -> REDIS.getMappedPort(6379));
        registry.add("spring.redis.password", () -> "");
        registry.add("brainid.server.authz.uri", () -> TEST_ISSUER);
        registry.add("brainid.oidc.metadata.issuer", () -> TEST_ISSUER);
        registry.add("brainid.auth.jwt.secret", () -> JWT_SECRET);
        registry.add("brainid.auth.jwt.refresh.secret", () -> JWT_REFRESH_SECRET);
        registry.add("brainid.auth.jwt.issuer", () -> TEST_ISSUER);
        registry.add("brainid.crypto.reciprocal", () -> JWT_REFRESH_SECRET);
    }

    @Test
    void startsWithOauthProtocolEndpointsEnabled() {
        assertThat(applicationContext.getBean(Application.class)).isNotNull();
        assertThat(applicationContext.getBean(AuthorizationEndpoint.class)).isNotNull();
        assertThat(applicationContext.getBean(TokenEndpoint.class)).isNotNull();
    }

    @Test
    void resolvesUserAuthenticationManagerAsDefault() {
        assertThat(applicationContext.getBean(AuthenticationManager.class))
                .isSameAs(applicationContext.getBean("oauth20UserAuthenticationManager"));
    }

    @Test
    void oidcDiscoveryUsesExternalIssuerAndProtocolEndpoints() throws Exception {
        mockMvc.perform(get("/apis/brainid.tolim.cn/v1alpha1/authz/oauth/v20/.well-known/openid-configuration"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.issuer").value(TEST_ISSUER))
                .andExpect(jsonPath("$.authorization_endpoint")
                        .value(TEST_ISSUER + "/apis/brainid.tolim.cn/v1alpha1/authz/oauth/v20/authorize"))
                .andExpect(jsonPath("$.token_endpoint")
                        .value(TEST_ISSUER + "/apis/brainid.tolim.cn/v1alpha1/authz/oauth/v20/token"))
                .andExpect(jsonPath("$.revocation_endpoint")
                        .value(TEST_ISSUER + "/apis/brainid.tolim.cn/v1alpha1/authz/oauth/v20/revoke"))
                .andExpect(jsonPath("$.end_session_endpoint")
                        .value(TEST_ISSUER + ApiVersion.PREFIX + "/force/logout"));
    }

    @Test
    void jwksExposesOnlyPublicKeys() throws Exception {
        MvcResult result = mockMvc.perform(get(
                        "/apis/brainid.tolim.cn/v1alpha1/authz/oauth/v20/jwks"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type",
                        org.hamcrest.Matchers.containsString("application/json")))
                .andReturn();
        String body = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(body).contains("\"kid\"", "\"n\"", "\"e\"");
        assertThat(body).doesNotContain("\"d\"", "\"p\"", "\"q\"");
    }

    @Test
    void loginSucceedsAndKeepsTheRefreshTokenOutOfTheResponseBody() throws Exception {
        seed();
        MockHttpSession session = new MockHttpSession();
        MvcResult options = mockMvc.perform(get(SIGN_PATH + "/login/get").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn();
        String state = JsonPath.read(
                options.getResponse().getContentAsString(StandardCharsets.UTF_8),
                "$.data.state");
        MvcResult login = signIn(session, state);
        String body = login.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(JsonPath.<Integer>read(body, "$.code")).isZero();
        assertThat(JsonPath.<String>read(body, "$.data.token")).isNotBlank();
        assertThat(JsonPath.<Integer>read(body, "$.data.expired")).isPositive();
        assertThat(login.getResponse().getHeader("Set-Cookie"))
                .startsWith("BRAINID_REFRESH_TOKEN=")
                .contains("HttpOnly")
                .contains("SameSite=Lax")
                .contains("Path=/");
        assertThat(body).doesNotContain("refresh_token");
    }

    @Test
    void loginFailureAndLockAreRejected() throws Exception {
        seed();
        MockHttpSession session = new MockHttpSession();
        String state = loginState(session);
        MvcResult failure = signIn(session, state, "wrong-password");
        assertThat(JsonPath.<Integer>read(
                failure.getResponse().getContentAsString(StandardCharsets.UTF_8), "$.code"))
                .isEqualTo(2);
        jdbcTemplate.update("update brainid_userinfo set islocked = 5 where username = 'alice'");
        MvcResult locked = signIn(new MockHttpSession(), loginState(new MockHttpSession()));
        assertThat(JsonPath.<Integer>read(
                locked.getResponse().getContentAsString(StandardCharsets.UTF_8), "$.code"))
                .isEqualTo(2);
    }

    @Test
    void publicLoginRejectsTrustedMissingStateAndPasswordlessRequests() throws Exception {
        seed();
        MockHttpSession session = new MockHttpSession();
        String state = loginState(session);

        MvcResult trusted = mockMvc.perform(post(SIGN_PATH + "/login/signin")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "alice",
                                  "password": "",
                                  "state": "%s",
                                  "authType": "trusted"
                                }
                                """.formatted(state)))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(JsonPath.<Integer>read(
                trusted.getResponse().getContentAsString(StandardCharsets.UTF_8), "$.code"))
                .isNotZero();

        MvcResult missingState = mockMvc.perform(post(SIGN_PATH + "/login/signin")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "alice",
                                  "password": "BrainID!123",
                                  "authType": "normal"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(JsonPath.<Integer>read(
                missingState.getResponse().getContentAsString(StandardCharsets.UTF_8), "$.code"))
                .isNotZero();

        MvcResult passwordless = mockMvc.perform(post(SIGN_PATH + "/login/signin")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "alice",
                                  "password": "",
                                  "state": "%s",
                                  "authType": "normal"
                                }
                                """.formatted(state)))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(JsonPath.<Integer>read(
                passwordless.getResponse().getContentAsString(StandardCharsets.UTF_8), "$.code"))
                .isNotZero();
    }

    @Test
    void mfaWithoutChallengeIsRejectedAndCasTicketIsRequired() throws Exception {
        MvcResult mfa = mockMvc.perform(post(SIGN_PATH + "/login/mfa")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "alice",
                                  "authType": "mobile"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(JsonPath.<Integer>read(
                mfa.getResponse().getContentAsString(StandardCharsets.UTF_8), "$.code"))
                .isNotZero();

        mockMvc.perform(get(SIGN_PATH + "/login/trust").param("ticket", ""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("CAS_TICKET_REQUIRED"));
    }

    @Test
    void refreshTokenIsPostOnly() throws Exception {
        mockMvc.perform(get(SIGN_PATH + "/auth/token/refresh")
                        .param("refresh_token", "invalid"))
                .andExpect(status().isMethodNotAllowed());
    }

    @Test
    void captchaIsMountedUnderSign() throws Exception {
        mockMvc.perform(get(SIGN_PATH + "/captcha").param("captcha", "text"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.image").isNotEmpty());
    }

    private String loginState(MockHttpSession session) throws Exception {
        MvcResult options = mockMvc.perform(get(SIGN_PATH + "/login/get").session(session))
                .andExpect(status().isOk())
                .andReturn();
        return JsonPath.read(
                options.getResponse().getContentAsString(StandardCharsets.UTF_8),
                "$.data.state");
    }

    private MvcResult signIn(MockHttpSession session, String state) throws Exception {
        return signIn(session, state, "BrainID!123");
    }

    private MvcResult signIn(MockHttpSession session, String state,
                             String password) throws Exception {
        return mockMvc.perform(post(SIGN_PATH + "/login/signin")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "alice",
                                  "password": "%s",
                                  "state": "%s",
                                  "authType": "normal"
                                }
                                """.formatted(password, state)))
                .andExpect(status().isOk())
                .andReturn();
    }

    private void seed() {
        jdbcTemplate.update("delete from brainid_history_login");
        jdbcTemplate.update("delete from brainid_userinfo");
        jdbcTemplate.update("delete from brainid_apps_oauth_client_details");
        jdbcTemplate.update("delete from brainid_apps");
        jdbcTemplate.update("delete from brainid_institutions");
        jdbcTemplate.update("delete from brainid_cnf_password_policy");

        jdbcTemplate.update("""
                insert into brainid_institutions
                    (id, name, fullname, domain, status, instid, defaulturi)
                values ('inst-1', 'BrainID', 'BrainID', 'localhost', 1, 'inst-1',
                        'http://localhost:9000')
                """);
        jdbcTemplate.update("""
                insert into brainid_cnf_password_policy
                    (id, minlength, maxlength, lowercase, uppercase, digits,
                     specialchar, attempts, duration, expiration, username,
                     history, dictionary, alphabetical, numerical, qwerty,
                     occurances)
                values ('policy-1', 8, 64, 1, 1, 1, 1, 5, 30, 0, 0, 0, 0, 0, 0, 0, 0)
                """);
        jdbcTemplate.update("""
                insert into brainid_userinfo
                    (id, username, password, decipherable, authntype, mobile, email,
                     displayname, logincount, online, status, islocked,
                     badpasswordcount, passwordsettype, instid)
                values ('user-1', 'alice', ?, '', 0, '13800000000',
                        'alice@example.test', 'Alice', 0, 0, 1, 1, 0, 0, 'inst-1')
                """, passwordEncoder.encode("BrainID!123"));
        jdbcTemplate.update("""
                insert into brainid_apps
                    (id, appname, loginurl, protocol, status, instid)
                values ('test-client', 'Test Client', 'http://localhost:8080/callback',
                        'OAuth2', 1, 'inst-1')
                """);
        jdbcTemplate.update("""
                insert into brainid_apps_oauth_client_details
                    (client_id, client_secret, scope, authorized_grant_types,
                     web_server_redirect_uri, access_token_validity,
                     refresh_token_validity, approvalprompt, autoapprove, pkce,
                     protocol, instid, issuer, signature, subject, userinforesponse)
                values ('test-client', ?, 'profile', 'authorization_code,refresh_token',
                        'http://localhost:8080/callback', 3600, 86400, 'auto', 'true',
                        'YES', 'OAuth2', 'inst-1', ?, 'RS256', 'username', 'Normal')
                """, reciprocalEncoder.encode("test-secret"), TEST_ISSUER);
    }

    static boolean externalDatabaseConfigured() {
        return databaseSetting("BRAINID_TEST_DATABASE_URL", "brainid.test.database.url") != null;
    }

    private static String requiredSetting(String environmentName, String propertyName) {
        String value = databaseSetting(environmentName, propertyName);
        if (value == null) {
            throw new IllegalStateException(
                    environmentName + " must be configured for database tests");
        }
        return value;
    }

    private static String databaseSetting(String environmentName, String propertyName) {
        String value = System.getenv(environmentName);
        if (value == null || value.isBlank()) {
            value = System.getProperty(propertyName);
        }
        return value == null || value.isBlank() ? null : value;
    }
}
