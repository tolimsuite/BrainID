package cn.tolim.brainid.sso;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import cn.dev33.satoken.filter.SaTokenContextFilterForJakartaServlet;
import cn.tolim.brainid.application.service.ClientRegistration;
import cn.tolim.brainid.application.service.ClientRegistry;
import cn.tolim.brainid.communal.core.contract.ApiVersion;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.communal.test.db.TestPostgres;
import cn.tolim.brainid.communal.test.redis.TestRedis;
import cn.tolim.brainid.communal.web.filter.RequestContextFilter;
import cn.tolim.brainid.communal.web.routing.ApiPrefixFilter;
import cn.tolim.brainid.core.identity.domain.Account;
import cn.tolim.brainid.core.identity.domain.LoginName;
import cn.tolim.brainid.core.identity.repository.LocalIdentityRepository;
import cn.tolim.brainid.core.session.error.SessionErrorCodes;
import cn.tolim.brainid.protocol.oauth2.config.AuthorizationServerSettingsFactory;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.util.MultiValueMap;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(classes = SsoApplication.class)
class SsoApplicationTest {

    private static final String LOGIN_NAME = "alice";
    private static final String PASSWORD = "correct horse battery staple";
    private static final String ISSUER = "http://localhost:7841";
    private static final String CLIENT_ID = "sso-test-client";
    private static final String REDIRECT_URI = "https://portal.example.com/callback";
    private static final String PKCE_VERIFIER = "verifier-0123456789-0123456789-0123456789";

    private static final TestPostgres POSTGRES = new TestPostgres();
    private static final TestRedis REDIS = new TestRedis();

    static {
        try {
            POSTGRES.migrate(Path.of(System.getProperty("brainid.db.dir")));
        } catch (Exception e) {
            throw new IllegalStateException("cannot migrate the sso test database", e);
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
        registry.add("brainid.oauth2.issuer", () -> ISSUER);
        registry.add("brainid.sso.login-rate-limit.limit", () -> "100");
    }

    @Autowired
    private WebApplicationContext applicationContext;

    @Autowired
    @Qualifier("springSecurityFilterChain")
    private Filter springSecurityFilterChain;

    @Autowired
    private RequestContextFilter requestContextFilter;

    @Autowired
    private ApiPrefixFilter apiPrefixFilter;

    @Autowired
    private CryptoFacade cryptoFacade;

    @Autowired
    private LocalIdentityRepository accounts;

    @Autowired
    private ClientRegistry clientRegistry;

    @Autowired
    private JsonMapper jsonMapper;

    private MockMvc mockMvc;
    private long accountId;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(this.applicationContext)
                .addFilters(new SaTokenContextFilterForJakartaServlet(), this.springSecurityFilterChain,
                        this.requestContextFilter, this.apiPrefixFilter)
                .build();
        Account account = this.accounts.findAccountByLoginName(LoginName.of(LOGIN_NAME))
                .orElseGet(() -> this.accounts.createAccount(LoginName.of(LOGIN_NAME), "Alice"));
        if (this.accounts.findPasswordCredential(account.id()).isEmpty()) {
            this.accounts.setPasswordCredential(account.id(), this.cryptoFacade.passwordHasher().hash(PASSWORD));
        }
        this.accountId = account.id();
    }

    @Test
    void logsInReadsAndRevokesTheSession() throws Exception {
        MvcResult login = this.mockMvc.perform(post(ApiVersion.path("auth/sessions"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(PASSWORD)))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", ApiVersion.path("auth/sessions/current")))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.session.tokenName").value("brainid-sso"))
                .andExpect(jsonPath("$.session.tokenValue").isNotEmpty())
                .andExpect(jsonPath("$.accountId").value(Long.toString(this.accountId)))
                .andExpect(jsonPath("$.loginName").value(LOGIN_NAME))
                .andExpect(jsonPath("$.method").value("PASSWORD"))
                .andReturn();

        Map<String, Object> session = session(login);
        String tokenName = (String) session.get("tokenName");
        String tokenValue = (String) session.get("tokenValue");
        assertThat(tokenName).isNotBlank();
        assertThat(tokenValue).isNotBlank();

        this.mockMvc.perform(get(ApiVersion.path("auth/sessions/current")).header(tokenName, tokenValue))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.loginId").value(Long.toString(this.accountId)));

        this.mockMvc.perform(delete(ApiVersion.path("auth/sessions/current")).header(tokenName, tokenValue))
                .andExpect(status().isNoContent());

        this.mockMvc.perform(get(ApiVersion.path("auth/sessions/current")).header(tokenName, tokenValue))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(SessionErrorCodes.LOGIN_REQUIRED));
    }

    @Test
    void rejectsInvalidCredentialsWithTheSharedErrorEnvelope() throws Exception {
        this.mockMvc.perform(post(ApiVersion.path("auth/sessions"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("wrong-password")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_FAILED"));
    }

    @Test
    void rejectsAMalformedLoginNameBeforeAuthentication() throws Exception {
        this.mockMvc.perform(post(ApiVersion.path("auth/sessions"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"loginName\":\"a\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    @Test
    void publishesOidcDiscoveryOutsideTheVersionedPrefix() throws Exception {
        this.mockMvc.perform(get("/.well-known/openid-configuration"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.issuer").value(ISSUER))
                .andExpect(jsonPath("$.authorization_endpoint")
                        .value(ISSUER + ApiVersion.path("oauth2/authorize")));
    }

    @Test
    void authorizesASessionAndRedirectsToTheConsentPage() throws Exception {
        if (this.clientRegistry.findByClientId(CLIENT_ID).isEmpty()) {
            this.clientRegistry.register(new ClientRegistration(
                    CLIENT_ID,
                    "Reporting Portal",
                    List.of(REDIRECT_URI),
                    List.of("authorization_code"),
                    List.of("openid", "profile"),
                    List.of(),
                    List.of(),
                    900,
                    null));
        }
        SessionTokens tokens = loginSession();
        String challenge = Base64.getUrlEncoder().withoutPadding().encodeToString(
                this.cryptoFacade.digests().sha256(PKCE_VERIFIER.getBytes(StandardCharsets.US_ASCII)));

        MvcResult authorization = this.mockMvc.perform(
                        get(AuthorizationServerSettingsFactory.AUTHORIZATION_ENDPOINT)
                                .header(tokens.tokenName(), tokens.tokenValue())
                                .queryParam("response_type", "code")
                                .queryParam("client_id", CLIENT_ID)
                                .queryParam("redirect_uri", REDIRECT_URI)
                                .queryParam("scope", "openid profile")
                                .queryParam("state", "client-state")
                                .queryParam("code_challenge", challenge)
                                .queryParam("code_challenge_method", "S256"))
                .andExpect(status().is3xxRedirection())
                .andReturn();

        String location = authorization.getResponse().getRedirectedUrl();
        assertThat(location).startsWith("http://localhost" + ApiVersion.path("oauth2/consent") + "?");
        MultiValueMap<String, String> parameters =
                UriComponentsBuilder.fromUriString(location).build().getQueryParams();
        String clientId = decode(parameters.getFirst("client_id"));
        String scope = decode(parameters.getFirst("scope"));
        String state = decode(parameters.getFirst("state"));
        assertThat(clientId).isEqualTo(CLIENT_ID);
        assertThat(scope).isEqualTo("openid profile");
        assertThat(state).isNotBlank();

        this.mockMvc.perform(get(ApiVersion.path("oauth2/consent"))
                        .header(tokens.tokenName(), tokens.tokenValue())
                        .queryParam("client_id", clientId)
                        .queryParam("scope", scope)
                        .queryParam("state", state))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Reporting Portal")));
    }

    private SessionTokens loginSession() throws Exception {
        MvcResult result = this.mockMvc.perform(post(ApiVersion.path("auth/sessions"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(PASSWORD)))
                .andExpect(status().isCreated())
                .andReturn();
        Map<String, Object> session = session(result);
        return new SessionTokens((String) session.get("tokenName"), (String) session.get("tokenValue"));
    }

    private String loginBody(String password) throws Exception {
        return this.jsonMapper.writeValueAsString(Map.of("loginName", LOGIN_NAME, "password", password));
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> session(MvcResult result) throws Exception {
        Map<String, Object> body = this.jsonMapper.readValue(result.getResponse().getContentAsByteArray(), Map.class);
        return (Map<String, Object>) body.get("session");
    }

    private static String decode(String value) {
        return URLDecoder.decode(value, StandardCharsets.UTF_8);
    }

    private record SessionTokens(String tokenName, String tokenValue) {
    }
}