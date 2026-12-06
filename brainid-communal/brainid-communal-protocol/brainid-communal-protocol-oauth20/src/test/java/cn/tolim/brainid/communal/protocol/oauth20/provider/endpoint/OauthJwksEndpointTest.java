package cn.tolim.brainid.communal.protocol.oauth20.provider.endpoint;

import cn.tolim.brainid.communal.core.constant.web.ContentType;
import cn.tolim.brainid.communal.crypto.CryptoFacade;
import cn.tolim.brainid.communal.crypto.jose.JWKSetKeyStore;
import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;
import cn.tolim.brainid.communal.data.apps.entity.BaseClientDetails;
import cn.tolim.brainid.communal.data.keys.SigningKey;
import cn.tolim.brainid.communal.data.keys.SigningKeyAlgorithm;
import cn.tolim.brainid.communal.data.keys.SigningKeyPurpose;
import cn.tolim.brainid.communal.data.keys.SigningKeyRepository;
import cn.tolim.brainid.communal.data.keys.SigningKeyStatus;
import cn.tolim.brainid.communal.protocol.oauth20.signing.ManagedSigningKeyProvider;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class OauthJwksEndpointTest {

    private static JWKSetKeyStore defaultJwkSetKeyStore;
    private static CryptoFacade.GeneratedKeyPair managedPair;
    private static CryptoFacade.GeneratedKeyPair clientPair;

    private final SigningKeyRepository signingKeyRepository = mock(SigningKeyRepository.class);

    @BeforeAll
    static void generateKeys() {
        PasswordReciprocal.setReciprocalKey("0123456789abcdef0123456789abcdef");
        managedPair = CryptoFacade.generateSigningKeyPair("RS256");
        clientPair = CryptoFacade.generateSigningKeyPair("RS256");
        defaultJwkSetKeyStore = new JWKSetKeyStore(
                "{\"keys\": [" + publicJwkJson(managedPair, "brainid_rsa") + "]}");
    }

    @Test
    void returnsTheDefaultJwksWithoutClientId() throws Exception {
        OauthJwksEndpoint endpoint = endpoint(client());

        String body = endpoint.buildMetadata(new MockHttpServletRequest(),
                new MockHttpServletResponse(), null, null, ContentType.JSON);

        assertThat(JWKSet.parse(body).getKeys()).extracting(JWK::getKeyID)
                .containsExactly("brainid_rsa");
    }

    @Test
    void returnsManagedPublicKeysForClientsWithoutTheirOwnKeys() {
        BaseClientDetails client = client();
        client.setAlgorithm("none");
        when(signingKeyRepository.findPublished("inst-1", SigningKeyPurpose.OAUTH))
                .thenReturn(List.of(
                        signingKey("oauth-1", SigningKeyStatus.ACTIVE),
                        signingKey("oauth-2", SigningKeyStatus.RETIRED)));
        OauthJwksEndpoint endpoint = endpoint(client);
        MockHttpServletResponse response = new MockHttpServletResponse();

        String body = endpoint.buildMetadata(new MockHttpServletRequest(), response, null,
                "client-1", ContentType.JSON);

        JWKSet jwks = parse(body);
        assertThat(jwks.getKeys()).extracting(JWK::getKeyID)
                .containsExactly("oauth-1", "oauth-2");
        assertThat(jwks.getKeys().getFirst().getAlgorithm()).isEqualTo(JWSAlgorithm.RS256);
        assertThat(jwks.getKeys().getFirst().getKeyUse().getValue()).isEqualTo("sig");
        assertThat(((RSAKey) jwks.getKeys().getFirst()).getModulus()).isNotNull();
        assertThat(body).doesNotContain("fingerprint");
        assertThat(response.getContentType()).isEqualTo(ContentType.APPLICATION_JSON_UTF8);
    }

    @Test
    void keepsClientOwnJwksWhenTheClientHasSigningKeys() {
        BaseClientDetails client = client();
        client.setSignature("RS256");
        client.setSignatureKey(publicJwkJson(clientPair, "client-key"));
        client.setAlgorithm("none");
        when(signingKeyRepository.findPublished("inst-1", SigningKeyPurpose.OAUTH))
                .thenReturn(List.of(signingKey("oauth-1", SigningKeyStatus.ACTIVE)));
        OauthJwksEndpoint endpoint = endpoint(client);

        String body = endpoint.buildMetadata(new MockHttpServletRequest(),
                new MockHttpServletResponse(), null, "client-1", ContentType.JSON);

        assertThat(parse(body).getKeys()).extracting(JWK::getKeyID)
                .containsExactly("client-key");
    }

    private OauthJwksEndpoint endpoint(BaseClientDetails client) {
        OauthJwksEndpoint endpoint = new OauthJwksEndpoint(defaultJwkSetKeyStore,
                new ManagedSigningKeyProvider(signingKeyRepository));
        endpoint.setClientDetailsService((clientId, cached) -> client);
        return endpoint;
    }

    private static JWKSet parse(String body) {
        try {
            return JWKSet.parse(body);
        } catch (java.text.ParseException exception) {
            throw new IllegalStateException("JWKS response is not valid JSON", exception);
        }
    }

    private static BaseClientDetails client() {
        BaseClientDetails client = new BaseClientDetails();
        client.setClientId("client-1");
        client.setInstId("inst-1");
        return client;
    }

    private static SigningKey signingKey(String name, SigningKeyStatus status) {
        Instant now = Instant.now();
        return new SigningKey("id-" + name, "inst-1", name, SigningKeyPurpose.OAUTH,
                SigningKeyAlgorithm.RS256, managedPair.publicKeyPem(),
                PasswordReciprocal.getInstance().encode(managedPair.privateKeyPem()), status,
                "tester", now, now, null);
    }

    private static String publicJwkJson(CryptoFacade.GeneratedKeyPair pair, String keyId) {
        try {
            JWK publicJwk = JWK.parseFromPEMEncodedObjects(pair.publicKeyPem()).toPublicJWK();
            Map<String, Object> params = new LinkedHashMap<>(publicJwk.toJSONObject());
            params.put("kid", keyId);
            return JWK.parse(params).toJSONString();
        } catch (com.nimbusds.jose.JOSEException | java.text.ParseException exception) {
            throw new IllegalStateException("Test public key could not be converted", exception);
        }
    }
}