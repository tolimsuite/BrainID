package cn.tolim.brainid.communal.protocol.oauth20.par;

import cn.tolim.brainid.communal.core.config.ApplicationConfig;
import cn.tolim.brainid.communal.data.apps.entity.ClientDetails;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.InvalidRequestException;
import cn.tolim.brainid.communal.protocol.oauth20.jwt.crypto.sign.OAuthRsaSigner;
import cn.tolim.brainid.communal.protocol.oauth20.provider.ClientDetailsService;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JWSSigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.util.Base64URL;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Date;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RequestObjectParserTest {

    private static final String CLIENT_ID = "client-1";

    private static final String ISSUER = "https://oauth.example";

    private static final String REDIRECT_URI = "https://client.example/callback";

    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");

    private RSAKey publicJwk;
    private OAuthRsaSigner signer;
    private RequestObjectParser parser;

    @BeforeEach
    void setUp() throws Exception {
        publicJwk = JWKSet.parse(resource("rsa/rfc7515-public-jwks.json")).getKeys().get(0).toRSAKey();
        signer = new OAuthRsaSigner(resource("rsa/rfc7515-private-pkcs1.pem"));

        ApplicationConfig applicationConfig = mock(ApplicationConfig.class);
        when(applicationConfig.getAuthzUri()).thenReturn(ISSUER);
        ClientDetailsService clientDetailsService = mock(ClientDetailsService.class);
        ClientDetails registeredClient = client();
        when(clientDetailsService.loadClientByClientId(CLIENT_ID, true))
                .thenReturn(registeredClient);
        parser = new RequestObjectParser(clientDetailsService, applicationConfig,
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void signedRequestObjectIsMergedWithQueryParameters() {
        String requestObject = requestObject(CLIENT_ID, NOW.plusSeconds(60), REDIRECT_URI);

        Map<String, String> merged = parser.merge(requestObject, Map.of("state", "state-1"));

        assertThat(merged)
                .containsEntry("client_id", CLIENT_ID)
                .containsEntry("redirect_uri", REDIRECT_URI)
                .containsEntry("response_type", "code")
                .containsEntry("scope", "openid")
                .containsEntry("state", "state-1");
    }

    @Test
    void conflictingQueryParameterIsRejected() {
        String requestObject = requestObject(CLIENT_ID, NOW.plusSeconds(60), REDIRECT_URI);

        assertThatThrownBy(() -> parser.merge(requestObject,
                Map.of("redirect_uri", "https://other.example/callback")))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("conflicts");
    }

    @Test
    void clientMismatchIsRejected() {
        String requestObject = requestObject(CLIENT_ID, NOW.plusSeconds(60), REDIRECT_URI);

        assertThatThrownBy(() -> parser.merge(requestObject, Map.of("client_id", "client-2")))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("does not match");
    }

    @Test
    void expiredRequestObjectIsRejected() {
        String requestObject = requestObject(CLIENT_ID, NOW.minusSeconds(1), REDIRECT_URI);

        assertThatThrownBy(() -> parser.merge(requestObject, Map.of()))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("expired");
    }

    @Test
    void clientWithoutRegisteredKeyIsRejected() throws Exception {
        String requestObject = requestObject(CLIENT_ID, NOW.plusSeconds(60), REDIRECT_URI);
        ClientDetails unsigned = mock(ClientDetails.class);
        when(unsigned.getClientId()).thenReturn(CLIENT_ID);
        when(unsigned.getAdditionalInformation()).thenReturn(Map.<String, Object>of());
        when(unsigned.getSignatureKey()).thenReturn(null);
        ClientDetailsService clientDetailsService = mock(ClientDetailsService.class);
        when(clientDetailsService.loadClientByClientId(CLIENT_ID, true)).thenReturn(unsigned);
        ApplicationConfig applicationConfig = mock(ApplicationConfig.class);
        when(applicationConfig.getAuthzUri()).thenReturn(ISSUER);
        RequestObjectParser unsignedParser = new RequestObjectParser(
                clientDetailsService, applicationConfig, Clock.fixed(NOW, ZoneOffset.UTC));

        assertThatThrownBy(() -> unsignedParser.merge(requestObject, Map.of()))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("no registered request object signing key");
    }

    private ClientDetails client() {
        ClientDetails client = mock(ClientDetails.class);
        when(client.getClientId()).thenReturn(CLIENT_ID);
        when(client.getAdditionalInformation())
                .thenReturn(Map.<String, Object>of("jwks", resource("rsa/rfc7515-public-jwks.json")));
        return client;
    }

    private String requestObject(String clientId, Instant expiration, String redirectUri) {
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .issuer(clientId)
                .subject("alice")
                .audience(ISSUER)
                .issueTime(Date.from(NOW))
                .expirationTime(Date.from(expiration))
                .claim("client_id", clientId)
                .claim("redirect_uri", redirectUri)
                .claim("response_type", "code")
                .claim("scope", "openid")
                .build();
        JWSHeader header = new JWSHeader.Builder(JWSAlgorithm.RS256)
                .type(new JOSEObjectType("oauth-authz-req+jwt"))
                .jwk(publicJwk)
                .build();
        SignedJWT jwt = new SignedJWT(header, claims);
        try {
            jwt.sign(new RequestObjectSigner(signer));
        } catch (Exception e) {
            throw new IllegalStateException("Failed to sign the request object", e);
        }
        return jwt.serialize();
    }

    private static String resource(String path) {
        try (InputStream input = RequestObjectParserTest.class.getClassLoader().getResourceAsStream(path)) {
            if (input == null) {
                throw new IllegalStateException("Missing test resource: " + path);
            }
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static final class RequestObjectSigner implements JWSSigner {

        private final OAuthRsaSigner delegate;
        private final com.nimbusds.jose.jca.JCAContext jcaContext =
                new com.nimbusds.jose.jca.JCAContext();

        private RequestObjectSigner(OAuthRsaSigner delegate) {
            this.delegate = delegate;
        }

        @Override
        public Set<JWSAlgorithm> supportedJWSAlgorithms() {
            return Set.of(JWSAlgorithm.RS256);
        }

        @Override
        public com.nimbusds.jose.jca.JCAContext getJCAContext() {
            return jcaContext;
        }

        @Override
        public Base64URL sign(JWSHeader header, byte[] signingInput) {
            return Base64URL.encode(delegate.sign(signingInput));
        }
    }
}