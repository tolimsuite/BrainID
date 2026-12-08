package cn.tolim.brainid.protocol.oauth2.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

import cn.tolim.brainid.communal.core.contract.ApiVersion;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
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

@SpringBootTest(classes = ProtocolTestApplication.class, properties = {
        "brainid.oauth2.issuer=https://sso.example.com",
        "brainid.oauth2.login-page=/login",
        "brainid.oauth2.require-consent=true",
        "spring.liquibase.enabled=false",
        "spring.sql.init.mode=never"})
class ConsentFlowIntegrationTest {

    private static final String PKCE_VERIFIER = "verifier-0123456789-0123456789-0123456789";

    @Autowired
    private CryptoFacade cryptoFacade;

    @Autowired
    private WebApplicationContext applicationContext;

    @Autowired
    @Qualifier("springSecurityFilterChain")
    private Filter springSecurityFilterChain;

    private MockMvc mockMvc;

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
    }

    @Test
    void redirectsAnAuthenticatedAuthorizationRequestToTheConsentPage() throws Exception {
        MvcResult result = mockMvc.perform(get(AuthorizationServerSettingsFactory.AUTHORIZATION_ENDPOINT)
                        .header(ProtocolTestBeans.SESSION_HEADER, RecordingLoginSessionResolver.ALICE_SESSION)
                        .queryParam("response_type", "code")
                        .queryParam("client_id", ProtocolTestBeans.CLIENT_ID)
                        .queryParam("redirect_uri", ProtocolTestBeans.CLIENT_REDIRECT_URI)
                        .queryParam("scope", "openid profile")
                        .queryParam("state", "client-state")
                        .queryParam("code_challenge", pkceChallenge(PKCE_VERIFIER))
                        .queryParam("code_challenge_method", "S256"))
                .andExpect(status().is3xxRedirection())
                .andReturn();

        String location = result.getResponse().getRedirectedUrl();
        assertThat(location).startsWith("http://localhost" + ApiVersion.path("oauth2/consent") + "?");
        MultiValueMap<String, String> parameters =
                UriComponentsBuilder.fromUriString(location).build().getQueryParams();
        String clientId = decode(parameters.getFirst("client_id"));
        String scope = decode(parameters.getFirst("scope"));
        String state = decode(parameters.getFirst("state"));
        assertThat(clientId).isEqualTo(ProtocolTestBeans.CLIENT_ID);
        assertThat(scope).isEqualTo("openid profile");
        assertThat(state).isNotBlank();

        mockMvc.perform(get(ApiVersion.path("oauth2/consent"))
                        .header(ProtocolTestBeans.SESSION_HEADER, RecordingLoginSessionResolver.ALICE_SESSION)
                        .queryParam("client_id", clientId)
                        .queryParam("scope", scope)
                        .queryParam("state", state))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
                .andExpect(content().string(containsString("Reporting Portal")))
                .andExpect(content().string(containsString("name=\"scope\" value=\"profile\"")));
    }

    private String pkceChallenge(String verifier) {
        byte[] digest = cryptoFacade.digests().sha256(verifier.getBytes(StandardCharsets.US_ASCII));
        return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
    }

    private static String decode(String value) {
        return URLDecoder.decode(value, StandardCharsets.UTF_8);
    }
}