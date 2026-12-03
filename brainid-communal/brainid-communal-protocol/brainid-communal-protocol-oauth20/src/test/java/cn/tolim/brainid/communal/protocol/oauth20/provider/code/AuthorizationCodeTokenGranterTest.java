package cn.tolim.brainid.communal.protocol.oauth20.provider.code;

import cn.tolim.brainid.communal.core.constant.protocol.ConstsProtocols;
import cn.tolim.brainid.communal.crypto.password.DigestUtils;
import cn.tolim.brainid.communal.data.apps.entity.BaseClientDetails;
import cn.tolim.brainid.communal.data.apps.entity.ClientDetails;
import cn.tolim.brainid.communal.protocol.oauth20.common.OAuth2AccessToken;
import cn.tolim.brainid.communal.protocol.oauth20.common.OAuth2Constants;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.InvalidRequestException;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.OAuth2Exception;
import cn.tolim.brainid.communal.protocol.oauth20.provider.ClientDetailsService;
import cn.tolim.brainid.communal.protocol.oauth20.provider.OAuth2Authentication;
import cn.tolim.brainid.communal.protocol.oauth20.provider.OAuth2Request;
import cn.tolim.brainid.communal.protocol.oauth20.provider.TokenRequest;
import cn.tolim.brainid.communal.protocol.oauth20.provider.request.DefaultOAuth2RequestFactory;
import cn.tolim.brainid.communal.protocol.oauth20.provider.token.DefaultTokenServices;
import cn.tolim.brainid.communal.protocol.oauth20.provider.token.store.InMemoryTokenStore;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class AuthorizationCodeTokenGranterTest {

    private static final String CLIENT_ID = "client-1";
    private static final String REDIRECT_URI = "https://client.example/callback";

    private static ClientDetails clientDetails() {
        BaseClientDetails client = new BaseClientDetails(CLIENT_ID, "", "openid",
                OAuth2Constants.PARAMETER.GRANT_TYPE_AUTHORIZATION_CODE, "ROLE_CLIENT",
                REDIRECT_URI);
        client.setProtocol(ConstsProtocols.OAUTH20);
        client.setPkce(OAuth2Constants.PKCE_TYPE.PKCE_TYPE_NO);
        return client;
    }

    private static OAuth2Authentication storedAuthentication() {
        return storedAuthentication(null, null);
    }

    private static OAuth2Authentication storedAuthentication(String codeChallenge, String codeChallengeMethod) {
        Map<String, String> parameters = new HashMap<>();
        parameters.put(OAuth2Constants.PARAMETER.REDIRECT_URI, REDIRECT_URI);
        OAuth2Request request = new OAuth2Request(parameters, CLIENT_ID, Set.of(), true,
                Set.of("openid"), Set.of(), REDIRECT_URI, Set.of("code"),
                codeChallenge, codeChallengeMethod, Map.of());
        return new OAuth2Authentication(request, null);
    }

    @Test
    void authorizationCodeProducesAccessToken() throws Exception {
        ClientDetails client = clientDetails();
        OAuth2AccessToken accessToken = grant(client, storedAuthentication(), Map.of());

        assertNotNull(accessToken);
        assertFalse(accessToken.getValue().isBlank());
        assertEquals(Set.of("openid"), accessToken.getScope());
    }

    @Test
    void storedCodeChallengeRequiresVerifierEvenWhenPkceIsNotConfigured() throws Exception {
        ClientDetails client = clientDetails();
        OAuth2Authentication stored = storedAuthentication("verifier-1", "plain");

        assertThrows(OAuth2Exception.class, () -> grant(client, stored, Map.of()));
    }

    @Test
    void mismatchedVerifierIsRejected() throws Exception {
        ClientDetails client = clientDetails();
        OAuth2Authentication stored = storedAuthentication("verifier-1", "plain");

        assertThrows(OAuth2Exception.class, () -> grant(client, stored,
                Map.of(OAuth2Constants.PARAMETER.CODE_VERIFIER, "verifier-2")));
    }

    @Test
    void plainCodeChallengeIsAccepted() throws Exception {
        ClientDetails client = clientDetails();
        OAuth2Authentication stored = storedAuthentication("verifier-1", "plain");

        OAuth2AccessToken token = grant(client, stored,
                Map.of(OAuth2Constants.PARAMETER.CODE_VERIFIER, "verifier-1"));

        assertFalse(token.getValue().isBlank());
    }

    @Test
    void s256CodeChallengeIsAccepted() throws Exception {
        ClientDetails client = clientDetails();
        String expected = DigestUtils.digestBase64Url("verifier-1", DigestUtils.Algorithm.SHA256);
        OAuth2Authentication stored = storedAuthentication(expected, "S256");

        OAuth2AccessToken token = grant(client, stored,
                Map.of(OAuth2Constants.PARAMETER.CODE_VERIFIER, "verifier-1"));

        assertFalse(token.getValue().isBlank());
    }

    @Test
    void unsupportedCodeChallengeMethodIsRejected() throws Exception {
        ClientDetails client = clientDetails();
        OAuth2Authentication stored = storedAuthentication("verifier-1", "S512");

        assertThrows(InvalidRequestException.class, () -> grant(client, stored,
                Map.of(OAuth2Constants.PARAMETER.CODE_VERIFIER, "verifier-1")));
    }

    @Test
    void pkceRequiredClientMustSupplyCodeChallenge() throws Exception {
        BaseClientDetails client = (BaseClientDetails) clientDetails();
        client.setPkce(OAuth2Constants.PKCE_TYPE.PKCE_TYPE_YES);

        assertThrows(OAuth2Exception.class, () -> grant(client, storedAuthentication(), Map.of()));
    }

    private OAuth2AccessToken grant(ClientDetails client, OAuth2Authentication stored,
                                    Map<String, String> additionalParameters) throws Exception {
        ClientDetailsService clientDetailsService = (clientId, cached) -> client;
        InMemoryAuthorizationCodeServices codeServices = new InMemoryAuthorizationCodeServices();
        String code = codeServices.createAuthorizationCode(stored);
        DefaultTokenServices tokenServices = new DefaultTokenServices();
        tokenServices.setTokenStore(new InMemoryTokenStore());
        tokenServices.setClientDetailsService(clientDetailsService);
        tokenServices.setSupportRefreshToken(false);
        tokenServices.afterPropertiesSet();
        AuthorizationCodeTokenGranter granter = new AuthorizationCodeTokenGranter(
                tokenServices, codeServices, clientDetailsService,
                new DefaultOAuth2RequestFactory(clientDetailsService));

        Map<String, String> parameters = new HashMap<>();
        parameters.put(OAuth2Constants.PARAMETER.GRANT_TYPE,
                OAuth2Constants.PARAMETER.GRANT_TYPE_AUTHORIZATION_CODE);
        parameters.put(OAuth2Constants.PARAMETER.CODE, code);
        parameters.put(OAuth2Constants.PARAMETER.REDIRECT_URI, REDIRECT_URI);
        parameters.putAll(additionalParameters);
        TokenRequest tokenRequest = new TokenRequest(parameters, CLIENT_ID, Set.of(),
                OAuth2Constants.PARAMETER.GRANT_TYPE_AUTHORIZATION_CODE);

        return granter.grant(OAuth2Constants.PARAMETER.GRANT_TYPE_AUTHORIZATION_CODE, tokenRequest);
    }
}
