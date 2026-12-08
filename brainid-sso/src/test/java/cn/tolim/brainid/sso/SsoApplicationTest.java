package cn.tolim.brainid.sso;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.verify;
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
import cn.tolim.brainid.core.identity.external.ExternalIdentity;
import cn.tolim.brainid.core.identity.domain.LoginName;
import cn.tolim.brainid.core.identity.repository.LocalIdentityRepository;
import cn.tolim.brainid.core.session.error.SessionErrorCodes;
import cn.tolim.brainid.notify.core.Notification;
import cn.tolim.brainid.notify.core.NotificationSender;
import cn.tolim.brainid.protocol.oauth2.config.AuthorizationServerSettingsFactory;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.BeforeEach;
import org.mockito.ArgumentCaptor;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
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

    private static final String SMS_PHONE = "+8613800138001";
    private static final String EMAIL_ADDRESS = "alice@example.com";
    private static final String LOGIN_NAME = "alice";
    private static final String PASSWORD = "correct horse battery staple";
    private static final String ISSUER = "http://localhost:7841";
    private static final String CLIENT_ID = "sso-test-client";
    private static final String REDIRECT_URI = "https://portal.example.com/callback";
    private static final String PKCE_VERIFIER = "verifier-0123456789-0123456789-0123456789";
    private static final String RESET_ORIGINAL_PASSWORD = "original reset password";
    private static final String RESET_PASSWORD = "updated reset password";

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
        registry.add("brainid.authentication.web.login-rate-limit.limit", () -> "100");
        registry.add("brainid.notify.sms.secret-id", () -> "test-secret-id");
        registry.add("brainid.notify.sms.secret-key", () -> "test-secret-key");
        registry.add("brainid.notify.sms.sdk-app-id", () -> "test-sdk-app-id");
        registry.add("brainid.notify.sms.sign-name", () -> "TestSign");
        registry.add("brainid.notify.sms.template-id", () -> "test-template-id");
        registry.add("spring.mail.host", () -> "localhost");
        registry.add("brainid.notify.email.from", () -> "no-reply@example.com");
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

    @MockitoBean
    private NotificationSender tencentSmsNotificationSender;

    @MockitoBean
    private NotificationSender emailNotificationSender;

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
                .andExpect(jsonPath("$.loginId").value(Long.toString(this.accountId)))
                .andExpect(jsonPath("$.loginName").value(LOGIN_NAME));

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
    void sendsAnSmsCodeAndCreatesASession() throws Exception {
        bindSmsIdentity(SMS_PHONE);
        this.mockMvc.perform(post(ApiVersion.path("auth/sessions/sms-code"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"" + SMS_PHONE + "\"}"))
                .andExpect(status().isNoContent())
                .andExpect(header().string("Cache-Control", "no-store"));

        ArgumentCaptor<Notification> sent = ArgumentCaptor.forClass(Notification.class);
        verify(this.tencentSmsNotificationSender).send(sent.capture());
        assertThat(sent.getValue().recipient()).isEqualTo(SMS_PHONE);
        String code = sent.getValue().body();

        this.mockMvc.perform(post(ApiVersion.path("auth/sessions/sms"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(this.jsonMapper.writeValueAsString(Map.of("phone", SMS_PHONE, "code", code))))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", ApiVersion.path("auth/sessions/current")))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.accountId").value(Long.toString(this.accountId)))
                .andExpect(jsonPath("$.method").value("SMS_CODE"));
    }

    @Test
    void sendsAnEmailCodeAndCreatesASession() throws Exception {
        bindIdentity("email", EMAIL_ADDRESS);
        this.mockMvc.perform(post(ApiVersion.path("auth/sessions/email-code"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + EMAIL_ADDRESS + "\"}"))
                .andExpect(status().isNoContent());

        ArgumentCaptor<Notification> sent = ArgumentCaptor.forClass(Notification.class);
        verify(this.emailNotificationSender).send(sent.capture());
        assertThat(sent.getValue().recipient()).isEqualTo(EMAIL_ADDRESS);
        String code = extractCode(sent.getValue().body());

        this.mockMvc.perform(post(ApiVersion.path("auth/sessions/email"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(this.jsonMapper.writeValueAsString(
                                Map.of("email", EMAIL_ADDRESS, "code", code))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accountId").value(Long.toString(this.accountId)))
                .andExpect(jsonPath("$.method").value("EMAIL_CODE"));
    }

    @Test
    void resetsThePasswordWithAVerificationCode() throws Exception {
        Account resetAccount = resetAccount();
        String phone = "+8613800138100";
        this.accounts.bindExternalIdentity(resetAccount.id(), new ExternalIdentity("sms", phone));

        String code = requestResetCode(phone);
        this.mockMvc.perform(post(ApiVersion.path("auth/password-reset"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "channel", "SMS",
                                "subject", phone,
                                "code", code,
                                "newPassword", RESET_PASSWORD))))
                .andExpect(status().isNoContent());

        this.mockMvc.perform(post(ApiVersion.path("auth/sessions"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "loginName", "reset-user", "password", RESET_ORIGINAL_PASSWORD))))
                .andExpect(status().isUnauthorized());

        this.mockMvc.perform(post(ApiVersion.path("auth/sessions"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "loginName", "reset-user", "password", RESET_PASSWORD))))
                .andExpect(status().isCreated());
    }

    @Test
    void rejectsAWeakPasswordReset() throws Exception {
        Account resetAccount = resetAccount();
        String phone = "+8613800138101";
        this.accounts.bindExternalIdentity(resetAccount.id(), new ExternalIdentity("sms", phone));

        String code = requestResetCode(phone);
        this.mockMvc.perform(post(ApiVersion.path("auth/password-reset"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "channel", "SMS",
                                "subject", phone,
                                "code", code,
                                "newPassword", "short"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PASSWORD_TOO_SHORT"));
    }

    @Test
    void rejectsAPasswordResetWithAWrongCode() throws Exception {
        this.mockMvc.perform(post(ApiVersion.path("auth/password-reset"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(this.jsonMapper.writeValueAsString(Map.of(
                                "channel", "SMS",
                                "subject", "+8613800138102",
                                "code", "000000",
                                "newPassword", RESET_PASSWORD))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_FAILED"));
    }

    @Test
    void rejectsAnSmsLoginWithAWrongCode() throws Exception {
        this.mockMvc.perform(post(ApiVersion.path("auth/sessions/sms"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"+8613800138002\",\"code\":\"000000\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTHENTICATION_FAILED"));
    }

    @Test
    void throttlesRepeatedSmsCodeRequests() throws Exception {
        String phone = "+8613800138003";
        this.mockMvc.perform(post(ApiVersion.path("auth/sessions/sms-code"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"" + phone + "\"}"))
                .andExpect(status().isNoContent());
        this.mockMvc.perform(post(ApiVersion.path("auth/sessions/sms-code"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"" + phone + "\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("VERIFICATION_CODE_THROTTLED"));
    }

    @Test
    void rejectsAMalformedPhoneNumber() throws Exception {
        this.mockMvc.perform(post(ApiVersion.path("auth/sessions/sms-code"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"12\"}"))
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
        ensureConsentClient();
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
        assertThat(location).startsWith("http://localhost:4200/consent?");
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

        MvcResult approval = this.mockMvc.perform(post(AuthorizationServerSettingsFactory.AUTHORIZATION_ENDPOINT)
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .header(tokens.tokenName(), tokens.tokenValue())
                        .param("client_id", CLIENT_ID)
                        .param("state", state)
                        .param("scope", "openid")
                        .param("scope", "profile"))
                .andExpect(status().is3xxRedirection())
                .andReturn();
        String approvalLocation = approval.getResponse().getRedirectedUrl();
        assertThat(approvalLocation).startsWith(REDIRECT_URI);
        assertThat(approvalLocation).contains("code=");
    }

    @Test
    void returnsTheConsentContextForTheCurrentSession() throws Exception {
        ensureConsentClient();
        SessionTokens tokens = loginSession();

        this.mockMvc.perform(get(ApiVersion.path("auth/oauth2/consent/context"))
                        .header(tokens.tokenName(), tokens.tokenValue())
                        .queryParam("client_id", CLIENT_ID)
                        .queryParam("scope", "openid profile"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.clientName").value("Reporting Portal"))
                .andExpect(jsonPath("$.principalName").value("Alice"))
                .andExpect(jsonPath("$.openidRequested").value(true))
                .andExpect(jsonPath("$.newScopes[0]").value("profile"));
    }

    private void ensureConsentClient() {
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
    }

    private void bindSmsIdentity(String phone) {
        bindIdentity("sms", phone);
    }

    private void bindIdentity(String provider, String subject) {
        ExternalIdentity identity = new ExternalIdentity(provider, subject);
        if (this.accounts.findAccountByExternalIdentity(identity).isEmpty()) {
            this.accounts.bindExternalIdentity(this.accountId, identity);
        }
    }

    private Account resetAccount() {
        Account account = this.accounts.findAccountByLoginName(LoginName.of("reset-user"))
                .orElseGet(() -> this.accounts.createAccount(LoginName.of("reset-user"), "Reset User"));
        if (this.accounts.findPasswordCredential(account.id()).isEmpty()) {
            this.accounts.setPasswordCredential(
                    account.id(), this.cryptoFacade.passwordHasher().hash(RESET_ORIGINAL_PASSWORD));
        }
        return account;
    }

    private String requestResetCode(String phone) throws Exception {
        this.mockMvc.perform(post(ApiVersion.path("auth/password-reset/code"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(this.jsonMapper.writeValueAsString(
                                Map.of("channel", "SMS", "subject", phone))))
                .andExpect(status().isNoContent());
        ArgumentCaptor<Notification> sent = ArgumentCaptor.forClass(Notification.class);
        verify(this.tencentSmsNotificationSender).send(sent.capture());
        return sent.getValue().body();
    }

    private static String extractCode(String body) {
        java.util.regex.Matcher matcher = java.util.regex.Pattern.compile("\\d{6}").matcher(body);
        if (!matcher.find()) {
            throw new IllegalStateException("notification body has no verification code");
        }
        return matcher.group();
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