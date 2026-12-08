package cn.tolim.brainid.protocol.oauth2.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;

import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.protocol.oauth2.config.AuthorizationServerSettingsFactory;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(classes = ProtocolTestApplication.class, properties = {
        "brainid.oauth2.issuer=https://sso.example.com",
        "brainid.oauth2.login-page=/login",
        "brainid.oauth2.require-consent=false",
        "spring.liquibase.enabled=false",
        "spring.sql.init.mode=never"})
public abstract class AbstractProtocolIntegrationTest {

    protected static final String STATE = "client-state";
    protected static final String PKCE_VERIFIER = "verifier-0123456789-0123456789-0123456789";

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    protected CryptoFacade cryptoFacade;

    @Autowired
    protected InMemoryClientRepository clients;

    @Autowired
    protected RecordingLoginSessionResolver sessions;

    @Autowired
    protected RecordingProtocolAuditSink auditSink;

    @Autowired
    private WebApplicationContext applicationContext;

    @Autowired
    @Qualifier("springSecurityFilterChain")
    private Filter springSecurityFilterChain;

    protected MockMvc mockMvc;

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        var postgres = ProtocolTestDatabase.instance();
        registry.add("spring.datasource.url", postgres::jdbcUrl);
        registry.add("spring.datasource.username", postgres::username);
        registry.add("spring.datasource.password", postgres::password);
    }

    @BeforeEach
    void createMockMvc() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(this.applicationContext)
                .addFilters(this.springSecurityFilterChain)
                .build();
        this.sessions.reset();
        this.auditSink.reset();
    }

    protected String pkceChallenge(String verifier) {
        byte[] digest = this.cryptoFacade.digests().sha256(verifier.getBytes(StandardCharsets.US_ASCII));
        return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
    }

    protected MockHttpServletRequestBuilder authorizationRequest(
            String clientId, String redirectUri, String scope) {
        MockHttpServletRequestBuilder request = get(AuthorizationServerSettingsFactory.AUTHORIZATION_ENDPOINT)
                .queryParam("response_type", "code")
                .queryParam("client_id", clientId)
                .queryParam("scope", scope)
                .queryParam("state", STATE);
        if (redirectUri != null) {
            request.queryParam("redirect_uri", redirectUri);
        }
        return request;
    }

    protected ResultActions authorize(
            String sessionToken, String clientId, String redirectUri, String scope, String codeChallenge)
            throws Exception {
        MockHttpServletRequestBuilder request = authorizationRequest(clientId, redirectUri, scope);
        if (codeChallenge != null) {
            request.queryParam("code_challenge", codeChallenge)
                    .queryParam("code_challenge_method", "S256");
        }
        return perform(request, sessionToken);
    }

    protected ResultActions perform(MockHttpServletRequestBuilder request, String sessionToken)
            throws Exception {
        if (sessionToken != null) {
            request.header(ProtocolTestBeans.SESSION_HEADER, sessionToken);
        }
        return this.mockMvc.perform(request);
    }

    protected ResultActions tokenRequest(String clientId, String secret, Map<String, String> form)
            throws Exception {
        return formPost(AuthorizationServerSettingsFactory.TOKEN_ENDPOINT, clientId, secret, form);
    }

    protected ResultActions formPost(String path, String clientId, String secret, Map<String, String> form)
            throws Exception {
        MockHttpServletRequestBuilder request = post(path)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .header(HttpHeaders.AUTHORIZATION, basicAuthorization(clientId, secret));
        form.forEach(request::param);
        return this.mockMvc.perform(request);
    }

    protected String authorizationCode(String sessionToken) throws Exception {
        MvcResult result = authorize(sessionToken, ProtocolTestBeans.CLIENT_ID,
                ProtocolTestBeans.CLIENT_REDIRECT_URI, "openid profile", pkceChallenge(PKCE_VERIFIER))
                .andReturn();
        return queryParameter(result, "code");
    }

    protected Map<String, Object> exchangeCode(String code) throws Exception {
        MvcResult result = tokenRequest(ProtocolTestBeans.CLIENT_ID, ProtocolTestBeans.CLIENT_SECRET, Map.of(
                "grant_type", "authorization_code",
                "code", code,
                "redirect_uri", ProtocolTestBeans.CLIENT_REDIRECT_URI,
                "code_verifier", PKCE_VERIFIER))
                .andReturn();
        return json(result);
    }

    protected static String basicAuthorization(String clientId, String secret) {
        String credentials = clientId + ":" + secret;
        return "Basic " + Base64.getEncoder().encodeToString(credentials.getBytes(StandardCharsets.UTF_8));
    }

    protected static String queryParameter(MvcResult result, String name) {
        String location = result.getResponse().getRedirectedUrl();
        if (location == null) {
            return null;
        }
        return UriComponentsBuilder.fromUriString(location).build().getQueryParams().getFirst(name);
    }

    @SuppressWarnings("unchecked")
    protected static Map<String, Object> json(MvcResult result) {
        try {
            return JSON.readValue(result.getResponse().getContentAsByteArray(), Map.class);
        } catch (Exception e) {
            throw new IllegalStateException("cannot read the protocol response", e);
        }
    }

    @SuppressWarnings("unchecked")
    protected static Map<String, Object> jwtClaims(String token) {
        String[] parts = token.split("\\.");
        if (parts.length != 3) {
            throw new IllegalArgumentException("not a compact jwt");
        }
        try {
            return JSON.readValue(Base64.getUrlDecoder().decode(parts[1]), Map.class);
        } catch (Exception e) {
            throw new IllegalStateException("cannot read the jwt claims", e);
        }
    }
}