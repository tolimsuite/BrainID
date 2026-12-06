package cn.tolim.brainid.communal.protocol.oauth20.oidc.idtoken;

import cn.tolim.brainid.communal.crypto.CryptoFacade;
import cn.tolim.brainid.communal.crypto.jwt.DefaultJwtSigningAndValidationService;
import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;
import cn.tolim.brainid.communal.data.action.ActionHttpHookService;
import cn.tolim.brainid.communal.data.action.ActionService;
import cn.tolim.brainid.communal.data.apps.entity.BaseClientDetails;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import cn.tolim.brainid.communal.data.keys.SigningKey;
import cn.tolim.brainid.communal.data.keys.SigningKeyAlgorithm;
import cn.tolim.brainid.communal.data.keys.SigningKeyPurpose;
import cn.tolim.brainid.communal.data.keys.SigningKeyRepository;
import cn.tolim.brainid.communal.data.keys.SigningKeyStatus;
import cn.tolim.brainid.communal.data.scope.ScopePermissionService;
import cn.tolim.brainid.communal.protocol.oauth20.common.DefaultOAuth2AccessToken;
import cn.tolim.brainid.communal.protocol.oauth20.common.OAuth2AccessToken;
import cn.tolim.brainid.communal.protocol.oauth20.provider.ClientDetailsService;
import cn.tolim.brainid.communal.protocol.oauth20.provider.OAuth2Authentication;
import cn.tolim.brainid.communal.protocol.oauth20.provider.OAuth2Request;
import cn.tolim.brainid.communal.protocol.oauth20.signing.ManagedSigningKeyProvider;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class OIDCIdTokenEnhancerManagedSigningTest {

    private static final String CLIENT_SIGNING_KEY =
            "0123456789012345678901234567890123456789012345678901234567890123";

    private static CryptoFacade.GeneratedKeyPair managedPair;
    private static String managedCiphertext;
    private static DefaultJwtSigningAndValidationService managedVerifier;

    private final ClientDetailsService clientDetailsService = mock(ClientDetailsService.class);
    private final SigningKeyRepository signingKeyRepository = mock(SigningKeyRepository.class);

    @BeforeAll
    static void generateManagedKey() throws Exception {
        PasswordReciprocal.setReciprocalKey("0123456789abcdef0123456789abcdef");
        managedPair = CryptoFacade.generateSigningKeyPair("RS256");
        managedCiphertext = PasswordReciprocal.getInstance().encode(managedPair.privateKeyPem());
        JWK publicJwk = JWK.parseFromPEMEncodedObjects(managedPair.publicKeyPem());
        managedVerifier = new DefaultJwtSigningAndValidationService(
                new JWKSet(List.of(publicJwk)).toString(), "oauth-1", "RS256");
    }

    @Test
    void signsTheIdTokenWithTheManagedKeyWhenTheClientHasNoSigningConfiguration() throws Exception {
        when(clientDetailsService.loadClientByClientId("client-1", true)).thenReturn(client());
        when(signingKeyRepository.findActive("inst-1", SigningKeyPurpose.OAUTH))
                .thenReturn(managedSigningKey());
        OIDCIdTokenEnhancer enhancer = enhancer();

        OAuth2AccessToken enhanced = enhance(enhancer, Set.of("openid"));

        String idToken = (String) enhanced.getAdditionalInformation().get("id_token");
        assertThat(idToken).isNotBlank();
        SignedJWT jwt = SignedJWT.parse(idToken);
        assertThat(jwt.getHeader().getAlgorithm()).isEqualTo(JWSAlgorithm.RS256);
        assertThat(jwt.getHeader().getKeyID()).isEqualTo("oauth-1");
        assertThat(managedVerifier.validateSignature(jwt)).isTrue();
        assertThat(jwt.getJWTClaimsSet().getSubject()).isEqualTo("client-1");
        assertThat(jwt.getJWTClaimsSet().getAudience()).containsExactly("client-1");
    }

    @Test
    void omitsTheIdTokenWhenNoManagedKeyIsActive() {
        when(clientDetailsService.loadClientByClientId("client-1", true)).thenReturn(client());
        when(signingKeyRepository.findActive("inst-1", SigningKeyPurpose.OAUTH)).thenReturn(null);
        OIDCIdTokenEnhancer enhancer = enhancer();

        OAuth2AccessToken enhanced = enhance(enhancer, Set.of("openid"));

        assertThat(enhanced.getAdditionalInformation()).doesNotContainKey("id_token");
    }

    @Test
    void prefersTheClientSigningConfigurationOverTheManagedKey() throws Exception {
        BaseClientDetails client = client();
        client.setSignature("HS256");
        client.setSignatureKey(CLIENT_SIGNING_KEY);
        when(clientDetailsService.loadClientByClientId("client-1", true)).thenReturn(client);
        OIDCIdTokenEnhancer enhancer = enhancer();

        OAuth2AccessToken enhanced = enhance(enhancer, Set.of("openid"));

        String idToken = (String) enhanced.getAdditionalInformation().get("id_token");
        assertThat(idToken).isNotBlank();
        SignedJWT jwt = SignedJWT.parse(idToken);
        assertThat(jwt.getHeader().getKeyID()).isEqualTo("client-1_sig");
        assertThat(jwt.getJWTClaimsSet().getStringClaim("kid")).isEqualTo("client-1_sig");
        verifyNoInteractions(signingKeyRepository);
    }

    @Test
    void skipsTheManagedKeyWhenManagedSigningIsDisabled() {
        when(clientDetailsService.loadClientByClientId("client-1", true)).thenReturn(client());
        when(signingKeyRepository.findActive("inst-1", SigningKeyPurpose.OAUTH))
                .thenReturn(managedSigningKey());
        OIDCIdTokenEnhancer enhancer = enhancer();
        enhancer.setManagedSigningEnabled(false);

        OAuth2AccessToken enhanced = enhance(enhancer, Set.of("openid"));

        assertThat(enhanced.getAdditionalInformation()).doesNotContainKey("id_token");
        verify(signingKeyRepository, never()).findActive("inst-1", SigningKeyPurpose.OAUTH);
    }

    private OIDCIdTokenEnhancer enhancer() {
        OIDCIdTokenEnhancer enhancer = new OIDCIdTokenEnhancer();
        enhancer.setClientDetailsService(clientDetailsService);
        enhancer.setAppsService(mock(AppsService.class));
        enhancer.setActionService(mock(ActionService.class));
        enhancer.setActionHttpHookService(mock(ActionHttpHookService.class));
        enhancer.setScopePermissionService(mock(ScopePermissionService.class));
        enhancer.setPermissionClaimsEnabled(false);
        enhancer.setManagedSigningKeyProvider(new ManagedSigningKeyProvider(signingKeyRepository));
        return enhancer;
    }

    private static OAuth2AccessToken enhance(OIDCIdTokenEnhancer enhancer, Set<String> scopes) {
        // The openid flow resolves the request-scoped user, which is anonymous here.
        RequestContextHolder.setRequestAttributes(
                new ServletRequestAttributes(new MockHttpServletRequest()));
        try {
            return enhancer.enhance(token(), authentication(scopes));
        } finally {
            RequestContextHolder.resetRequestAttributes();
        }
    }

    private static BaseClientDetails client() {
        BaseClientDetails client = new BaseClientDetails();
        client.setClientId("client-1");
        client.setInstId("inst-1");
        client.setIssuer("https://issuer.example.com");
        return client;
    }

    private static SigningKey managedSigningKey() {
        Instant now = Instant.now();
        return new SigningKey("key-1", "inst-1", "oauth-1", SigningKeyPurpose.OAUTH,
                SigningKeyAlgorithm.RS256, managedPair.publicKeyPem(), managedCiphertext,
                SigningKeyStatus.ACTIVE, "tester", now, now, null);
    }

    private static DefaultOAuth2AccessToken token() {
        DefaultOAuth2AccessToken token = new DefaultOAuth2AccessToken("access-token");
        token.setExpiration(new Date(System.currentTimeMillis() + 60_000));
        return token;
    }

    private static OAuth2Authentication authentication(Set<String> scopes) {
        OAuth2Request request = new OAuth2Request(Map.of(), "client-1", Set.of(), true, scopes,
                Set.of(), null, Set.of(), null, null, Map.of());
        return new OAuth2Authentication(request, null);
    }
}