package cn.tolim.brainid.communal.protocol.oauth20.assertion;

import cn.tolim.brainid.communal.core.config.ApplicationConfig;
import cn.tolim.brainid.communal.data.apps.entity.BaseClientDetails;
import cn.tolim.brainid.communal.protocol.oauth20.common.OAuth2Constants;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.InvalidClientException;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.InvalidGrantException;
import cn.tolim.brainid.communal.protocol.oauth20.jwt.crypto.sign.OAuthRsaSigner;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JWSSigner;
import com.nimbusds.jose.jca.JCAContext;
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
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class JwtAssertionServiceTest {

    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");

    private static final String AUTHZ_URI = "https://oauth.example";

    private static final String CLIENT_ID = "client-1";

    private static final String INST_ID = "inst-1";

    private static final String KID = "key-1";

    private OAuthClientKeyRepository clientKeyRepository;

    private JwtReplayRepository replayRepository;

    private JwtAssertionService service;

    private BaseClientDetails client;

    private OAuthRsaSigner signer;

    private String publicKeyPem;

    @BeforeEach
    void setUp() {
        clientKeyRepository = mock(OAuthClientKeyRepository.class);
        replayRepository = mock(JwtReplayRepository.class);
        ApplicationConfig config = new ApplicationConfig();
        config.setAuthzUri(AUTHZ_URI);
        service = new JwtAssertionService(clientKeyRepository, replayRepository, config,
                Clock.fixed(NOW, ZoneOffset.UTC));

        client = new BaseClientDetails();
        client.setClientId(CLIENT_ID);
        client.setInstId(INST_ID);

        publicKeyPem = resource("rsa/rfc7515-public-spki.pem");
        signer = new OAuthRsaSigner(resource("rsa/rfc7515-private-pkcs1.pem"));
    }

    @Test
    void missingAssertionIsRejected() {
        assertThatThrownBy(() -> service.verifyClientAssertion(client, "  "))
                .isInstanceOf(InvalidClientException.class)
                .hasMessageContaining("missing");
    }

    @Test
    void assertionThatIsNotAJwtIsRejected() {
        assertThatThrownBy(() -> service.verifyClientAssertion(client, "not-a-jwt"))
                .isInstanceOf(InvalidClientException.class)
                .hasMessageContaining("not a signed JWT");
    }

    @Test
    void unsupportedAlgorithmIsRejected() {
        String assertion = craftedAssertion(JWSAlgorithm.HS256, claims().build());

        assertThatThrownBy(() -> service.verifyClientAssertion(client, assertion))
                .isInstanceOf(InvalidClientException.class)
                .hasMessageContaining("algorithm is not supported");
    }

    @Test
    void assertionIssuedForAnotherClientIsRejected() {
        String assertion = craftedAssertion(JWSAlgorithm.RS256,
                claims().issuer("other-client").build());

        assertThatThrownBy(() -> service.verifyClientAssertion(client, assertion))
                .isInstanceOf(InvalidClientException.class)
                .hasMessageContaining("issuer is not the client");
    }

    @Test
    void assertionWithAnotherSubjectIsRejected() {
        String assertion = craftedAssertion(JWSAlgorithm.RS256,
                claims().subject("other-client").build());

        assertThatThrownBy(() -> service.verifyClientAssertion(client, assertion))
                .isInstanceOf(InvalidClientException.class)
                .hasMessageContaining("subject is not the client");
    }

    @Test
    void assertionForAnotherAudienceIsRejected() {
        String assertion = craftedAssertion(JWSAlgorithm.RS256,
                claims().audience("https://other.example").build());

        assertThatThrownBy(() -> service.verifyClientAssertion(client, assertion))
                .isInstanceOf(InvalidClientException.class)
                .hasMessageContaining("audience is not this provider");
    }

    @Test
    void expiredAssertionIsRejected() {
        String assertion = craftedAssertion(JWSAlgorithm.RS256,
                claims().expirationTime(Date.from(NOW)).build());

        assertThatThrownBy(() -> service.verifyClientAssertion(client, assertion))
                .isInstanceOf(InvalidClientException.class)
                .hasMessageContaining("expired");
        verify(replayRepository, never()).register(anyString(), anyString(), anyString(),
                any(), any());
    }

    @Test
    void assertionThatIsNotYetValidIsRejected() {
        String assertion = craftedAssertion(JWSAlgorithm.RS256,
                claims().notBeforeTime(Date.from(NOW.plusSeconds(30))).build());

        assertThatThrownBy(() -> service.verifyClientAssertion(client, assertion))
                .isInstanceOf(InvalidClientException.class)
                .hasMessageContaining("not yet valid");
    }

    @Test
    void assertionWithoutJtiIsRejected() {
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .issuer(CLIENT_ID)
                .subject(CLIENT_ID)
                .audience(AUTHZ_URI)
                .expirationTime(Date.from(NOW.plusSeconds(300)))
                .build();
        String assertion = craftedAssertion(JWSAlgorithm.RS256, claims);

        assertThatThrownBy(() -> service.verifyClientAssertion(client, assertion))
                .isInstanceOf(InvalidClientException.class)
                .hasMessageContaining("no jti");
    }

    @Test
    void clientWithoutAnActiveKeyIsRejected() {
        String assertion = craftedAssertion(JWSAlgorithm.RS256, claims().build());
        when(clientKeyRepository.listActive(INST_ID, CLIENT_ID)).thenReturn(List.of());

        assertThatThrownBy(() -> service.verifyClientAssertion(client, assertion))
                .isInstanceOf(InvalidClientException.class)
                .hasMessageContaining("no usable assertion signing key");
    }

    @Test
    void assertionWithAForgedSignatureIsRejected() {
        String assertion = withForgedSignature(signedAssertion(claims().build()));
        when(clientKeyRepository.listActive(INST_ID, CLIENT_ID))
                .thenReturn(List.of(activeKey()));

        assertThatThrownBy(() -> service.verifyClientAssertion(client, assertion))
                .isInstanceOf(InvalidClientException.class)
                .hasMessageContaining("signature is not valid");
    }

    @Test
    void replayedAssertionIsRejected() {
        when(clientKeyRepository.listActive(INST_ID, CLIENT_ID))
                .thenReturn(List.of(activeKey()));
        when(replayRepository.register(anyString(), anyString(), anyString(), any(), any()))
                .thenReturn(false);
        String assertion = signedAssertion(claims().build());

        assertThatThrownBy(() -> service.verifyClientAssertion(client, assertion))
                .isInstanceOf(InvalidClientException.class)
                .hasMessageContaining("already used");
    }

    @Test
    void validAssertionIsRegisteredAsUsed() {
        when(clientKeyRepository.listActive(INST_ID, CLIENT_ID))
                .thenReturn(List.of(activeKey()));
        when(replayRepository.register(anyString(), anyString(), anyString(), any(), any()))
                .thenReturn(true);
        String assertion = signedAssertion(claims().build());

        assertThatCode(() -> service.verifyClientAssertion(client, assertion))
                .doesNotThrowAnyException();
        verify(replayRepository).register(eq("jti-1"), eq(CLIENT_ID), eq(INST_ID), eq(NOW),
                eq(NOW.plusSeconds(300)));
    }

    @Test
    void grantAssertionFailureIsReportedAsInvalidGrant() {
        String assertion = craftedAssertion(JWSAlgorithm.RS256,
                claims().expirationTime(Date.from(NOW.minusSeconds(1))).build());

        assertThatThrownBy(() -> service.verifyGrantAssertion(client, assertion))
                .isInstanceOf(InvalidGrantException.class)
                .hasMessageContaining("expired")
                .hasCauseInstanceOf(RuntimeException.class);
    }

    private JWTClaimsSet.Builder claims() {
        return new JWTClaimsSet.Builder()
                .issuer(CLIENT_ID)
                .subject(CLIENT_ID)
                .audience(AUTHZ_URI + OAuth2Constants.ENDPOINT.ENDPOINT_TOKEN)
                .expirationTime(Date.from(NOW.plusSeconds(300)))
                .jwtID("jti-1");
    }

    private OAuthClientKey activeKey() {
        return new OAuthClientKey("key-row-1", INST_ID, CLIENT_ID, KID, "RS256", publicKeyPem,
                OAuthClientKeyStatus.ACTIVE, NOW, NOW);
    }

    private String signedAssertion(JWTClaimsSet claims) {
        SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(KID).build(),
                claims);
        try {
            jwt.sign(new FacadeRsaJwsSigner(signer));
        } catch (JOSEException exception) {
            throw new IllegalStateException("Failed to sign the assertion", exception);
        }
        return jwt.serialize();
    }

    private static String craftedAssertion(JWSAlgorithm algorithm, JWTClaimsSet claims) {
        JWSHeader header = new JWSHeader.Builder(algorithm).keyID(KID).build();
        return header.toBase64URL() + "." + claims.toPayload().toBase64URL() + "."
                + Base64URL.encode(new byte[]{1, 2, 3});
    }

    private static String withForgedSignature(String assertion) {
        int signatureStart = assertion.lastIndexOf('.') + 1;
        return assertion.substring(0, signatureStart) + Base64URL.encode(new byte[256]);
    }

    private static String resource(String path) {
        try (InputStream input = JwtAssertionServiceTest.class.getClassLoader()
                .getResourceAsStream(path)) {
            if (input == null) {
                throw new IllegalStateException("Missing test resource: " + path);
            }
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private static final class FacadeRsaJwsSigner implements JWSSigner {

        private final OAuthRsaSigner delegate;

        private final JCAContext jcaContext = new JCAContext();

        private FacadeRsaJwsSigner(OAuthRsaSigner delegate) {
            this.delegate = delegate;
        }

        @Override
        public Set<JWSAlgorithm> supportedJWSAlgorithms() {
            return Set.of(JWSAlgorithm.RS256);
        }

        @Override
        public JCAContext getJCAContext() {
            return jcaContext;
        }

        @Override
        public Base64URL sign(JWSHeader header, byte[] signingInput) {
            return Base64URL.encode(delegate.sign(signingInput));
        }
    }
}