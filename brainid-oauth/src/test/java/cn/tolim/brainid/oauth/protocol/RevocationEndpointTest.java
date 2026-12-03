package cn.tolim.brainid.oauth.protocol;

import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.core.http.AuthorizationHeaderUtils;
import cn.tolim.brainid.communal.protocol.oauth20.common.OAuth2AccessToken;
import cn.tolim.brainid.communal.protocol.oauth20.common.OAuth2Constants;
import cn.tolim.brainid.communal.protocol.oauth20.provider.OAuth2Authentication;
import cn.tolim.brainid.communal.protocol.oauth20.provider.OAuth2Request;
import cn.tolim.brainid.communal.protocol.oauth20.provider.token.DefaultTokenServices;
import cn.tolim.brainid.communal.protocol.oauth20.provider.token.store.InMemoryTokenStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class RevocationEndpointTest {

    private static final String ENDPOINT =
            ApiVersion.PREFIX + "/authz/oauth/v20/revoke";

    private ProviderManager clientAuthenticationManager;
    private InMemoryTokenStore tokenStore;
    private DefaultTokenServices tokenServices;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() throws Exception {
        clientAuthenticationManager = mock(ProviderManager.class);
        tokenStore = new InMemoryTokenStore();
        tokenServices = new DefaultTokenServices();
        tokenServices.setTokenStore(tokenStore);
        tokenServices.setSupportRefreshToken(true);
        tokenServices.setReuseRefreshToken(false);
        tokenServices.afterPropertiesSet();
        mockMvc = MockMvcBuilders.standaloneSetup(
                        new RevocationEndpoint(clientAuthenticationManager, tokenServices))
                .build();
    }

    @Test
    void rejectsMissingAuthenticationEvenWithClientId() throws Exception {
        OAuth2AccessToken token = tokenServices.createAccessToken(authentication("client-a"));

        mockMvc.perform(post(ENDPOINT)
                        .param("token", token.getValue())
                        .param("client_id", "client-a"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("invalid_client"));

        assertThat(tokenStore.readAccessToken(token.getValue())).isNotNull();
    }

    @Test
    void rejectsInvalidClientSecretWithoutRevokingToken() throws Exception {
        OAuth2AccessToken token = tokenServices.createAccessToken(authentication("client-a"));
        when(clientAuthenticationManager.authenticate(any()))
                .thenThrow(new BadCredentialsException("invalid secret"));

        mockMvc.perform(post(ENDPOINT)
                        .header("Authorization",
                                AuthorizationHeaderUtils.createBasic("client-a", "wrong"))
                        .param("token", token.getValue()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("invalid_client"));

        assertThat(tokenStore.readAccessToken(token.getValue())).isNotNull();
    }

    @Test
    void rejectsClientIdDifferentFromAuthenticatedClient() throws Exception {
        OAuth2AccessToken token = tokenServices.createAccessToken(authentication("client-a"));
        authenticateAs("client-a");

        mockMvc.perform(post(ENDPOINT)
                        .header("Authorization",
                                AuthorizationHeaderUtils.createBasic("client-a", "secret"))
                        .param("token", token.getValue())
                        .param("client_id", "client-b"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("invalid_client"));

        assertThat(tokenStore.readAccessToken(token.getValue())).isNotNull();
    }

    @Test
    void foreignClientCanAuthenticateButCannotRevokeTokenOwnedByAnotherClient()
            throws Exception {
        OAuth2AccessToken token = tokenServices.createAccessToken(authentication("client-b"));
        authenticateAs("client-a");

        mockMvc.perform(post(ENDPOINT)
                        .header("Authorization",
                                AuthorizationHeaderUtils.createBasic("client-a", "secret"))
                        .param("token", token.getValue()))
                .andExpect(status().isOk());

        assertThat(tokenStore.readAccessToken(token.getValue())).isNotNull();
        assertThat(tokenStore.readRefreshToken(token.getRefreshToken().getValue())).isNotNull();
    }

    @Test
    void authenticatedOwnerCanRevokeAccessAndRefreshTokens() throws Exception {
        OAuth2AccessToken token = tokenServices.createAccessToken(authentication("client-a"));
        authenticateAs("client-a");

        mockMvc.perform(post(ENDPOINT)
                        .header("Authorization",
                                AuthorizationHeaderUtils.createBasic("client-a", "secret"))
                        .param("token", token.getValue()))
                .andExpect(status().isOk());

        assertThat(tokenStore.readAccessToken(token.getValue())).isNull();
        assertThat(tokenStore.readRefreshToken(token.getRefreshToken().getValue())).isNull();
    }

    private void authenticateAs(String clientId) {
        Authentication authentication =
                new UsernamePasswordAuthenticationToken(clientId, null, List.of());
        when(clientAuthenticationManager.authenticate(any())).thenReturn(authentication);
    }

    private OAuth2Authentication authentication(String clientId) {
        Map<String, String> parameters = new HashMap<>();
        parameters.put(OAuth2Constants.PARAMETER.GRANT_TYPE,
                OAuth2Constants.PARAMETER.GRANT_TYPE_CLIENT_CREDENTIALS);
        OAuth2Request request = new OAuth2Request(
                parameters, clientId, Set.of(), true, Set.of("read"),
                Set.of(), null, Set.of(), null, null, Map.of());
        return new OAuth2Authentication(request, null);
    }
}
