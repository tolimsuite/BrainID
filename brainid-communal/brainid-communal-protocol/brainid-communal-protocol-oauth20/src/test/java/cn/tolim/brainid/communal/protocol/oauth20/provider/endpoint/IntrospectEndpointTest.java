package cn.tolim.brainid.communal.protocol.oauth20.provider.endpoint;

import cn.tolim.brainid.communal.core.http.HttpResponseAdapter;
import cn.tolim.brainid.communal.protocol.oauth20.common.OAuth2Constants;
import cn.tolim.brainid.communal.protocol.oauth20.provider.authentication.OAuth2ClientAuthenticator;
import cn.tolim.brainid.communal.protocol.oauth20.provider.token.DefaultTokenServices;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class IntrospectEndpointTest {

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        AuthenticationManager authenticationManager = mock(AuthenticationManager.class);
        when(authenticationManager.authenticate(any()))
                .thenReturn(new UsernamePasswordAuthenticationToken("client", "secret", List.of()));
        OAuth2ClientAuthenticator authenticator = new OAuth2ClientAuthenticator(authenticationManager);
        DefaultTokenServices tokenServices = mock(DefaultTokenServices.class);
        IntrospectEndpoint endpoint = new IntrospectEndpoint(
                new HttpResponseAdapter(), tokenServices, authenticator);
        mockMvc = MockMvcBuilders.standaloneSetup(endpoint).build();
    }

    @Test
    void rejectsGetRequests() throws Exception {
        mockMvc.perform(get(OAuth2Constants.ENDPOINT.ENDPOINT_BASE + "/introspect"))
                .andExpect(status().isMethodNotAllowed());
    }

    @Test
    void doesNotEchoTheSubmittedToken() throws Exception {
        String response = mockMvc.perform(post(OAuth2Constants.ENDPOINT.ENDPOINT_BASE + "/introspect")
                        .header("Authorization", "Basic Y2xpZW50OnNlY3JldA==")
                        .param("access_token", "secret-token-value"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        assertThat(response)
                .contains("\"active\":false")
                .doesNotContain("secret-token-value")
                .doesNotContain("\"token\"");
    }
}
