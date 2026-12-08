package cn.tolim.brainid.protocol.oauth2.web;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.communal.core.contract.ApiVersion;
import cn.tolim.brainid.communal.web.error.ApiExceptionHandler;
import cn.tolim.brainid.protocol.oauth2.config.OAuth2WebConfiguration;
import cn.tolim.brainid.protocol.oauth2.consent.ConsentPageConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationConsentService;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;
import org.springframework.security.oauth2.server.authorization.settings.AuthorizationServerSettings;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = ConsentPageController.class)
@Import({OAuth2WebConfiguration.class, ConsentPageConfiguration.class, ApiExceptionHandler.class,
        ConsentPageControllerTest.SettingsConfiguration.class})
class ConsentPageControllerTest {

    private static final String CONSENT_PATH = ApiVersion.path("oauth2/consent");

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RegisteredClientRepository clients;

    @MockitoBean
    private OAuth2AuthorizationConsentService consents;

    @BeforeEach
    void setUp() {
        when(clients.findByClientId("reports-client")).thenReturn(RegisteredClient.withId("7")
                .clientId("reports-client")
                .clientName("Reporting <Portal>")
                .clientAuthenticationMethod(ClientAuthenticationMethod.NONE)
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .redirectUri("https://portal.example.com/callback")
                .scope("openid")
                .scope("profile")
                .scope("email")
                .build());
    }

    @Test
    void rendersTheRequestedScopesAndPostsTheConsentBackToTheAuthorizationEndpoint() throws Exception {
        mockMvc.perform(get(CONSENT_PATH)
                        .param("client_id", "reports-client")
                        .param("scope", "openid profile email")
                        .param("state", "state-1")
                        .principal(() -> "42"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/html;charset=UTF-8"))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(header().string("Content-Security-Policy", containsString("form-action 'self'")))
                .andExpect(content().string(containsString(
                        "action=\"" + ApiVersion.path("oauth2/authorize") + "\"")))
                .andExpect(content().string(containsString("value=\"reports-client\"")))
                .andExpect(content().string(containsString("value=\"state-1\"")))
                .andExpect(content().string(containsString("Reporting &lt;Portal&gt;")))
                .andExpect(content().string(not(containsString("Reporting <Portal>"))))
                .andExpect(content().string(containsString("name=\"scope\" value=\"profile\"")))
                .andExpect(content().string(containsString("name=\"scope\" value=\"email\"")))
                .andExpect(content().string(containsString("name=\"scope\" value=\"openid\"")))
                .andExpect(content().string(containsString("Deny")));
    }

    @Test
    void postsDeviceConsentToTheDeviceVerificationEndpoint() throws Exception {
        mockMvc.perform(get(CONSENT_PATH)
                        .param("client_id", "reports-client")
                        .param("scope", "openid profile")
                        .param("state", "state-2")
                        .param("user_code", "ABCD-EFGH")
                        .principal(() -> "42"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(
                        "action=\"" + ApiVersion.path("oauth2/device_verification") + "\"")))
                .andExpect(content().string(containsString("name=\"user_code\" value=\"ABCD-EFGH\"")))
                .andExpect(content().string(containsString("ABCD-EFGH")));
    }

    @Test
    void rejectsARequestWithoutAClientId() throws Exception {
        mockMvc.perform(get(CONSENT_PATH)
                        .param("state", "state-3")
                        .principal(() -> "42"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsARegisteredClientThatNoLongerExists() throws Exception {
        mockMvc.perform(get(CONSENT_PATH)
                        .param("client_id", "unknown-client")
                        .param("scope", "profile")
                        .param("state", "state-4")
                        .principal(() -> "42"))
                .andExpect(status().isNotFound())
                .andExpect(content().string(containsString("CLIENT_NOT_FOUND")));
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class SettingsConfiguration {

        @Bean
        AuthorizationServerSettings authorizationServerSettings() {
            return AuthorizationServerSettings.builder()
                    .issuer("https://sso.example.com")
                    .authorizationEndpoint(ApiVersion.path("oauth2/authorize"))
                    .deviceVerificationEndpoint(ApiVersion.path("oauth2/device_verification"))
                    .build();
        }
    }
}