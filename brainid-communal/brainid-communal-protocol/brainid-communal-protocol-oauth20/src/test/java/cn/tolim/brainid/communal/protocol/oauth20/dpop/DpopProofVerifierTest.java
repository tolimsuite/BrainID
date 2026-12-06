package cn.tolim.brainid.communal.protocol.oauth20.dpop;

import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.protocol.oauth20.jwt.crypto.sign.OAuthRsaSigner;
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
import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DpopProofVerifierTest {

    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");

    private static final String TOKEN_URI =
            "https://oauth.example/apis/brainid.tolim.cn/v1alpha1/authz/oauth/v20/token";

    private RSAKey publicJwk;
    private OAuthRsaSigner signer;
    private Set<String> usedJti;
    private DpopProofVerifier verifier;

    @BeforeEach
    void setUp() throws Exception {
        publicJwk = JWKSet.parse(resource("rsa/rfc7515-public-jwks.json")).getKeys().get(0).toRSAKey();
        signer = new OAuthRsaSigner(resource("rsa/rfc7515-private-pkcs1.pem"));
        usedJti = new HashSet<>();
        DpopReplayGuard guard = (jti, issuedAt) -> usedJti.add(jti);
        verifier = new DpopProofVerifier(guard, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void validProofIsAcceptedAndThumbprinted() {
        String proof = proof(JWSAlgorithm.RS256, publicJwk, "POST", TOKEN_URI, NOW, "jti-1");

        String thumbprint = verifier.verify(proof, "POST", TOKEN_URI);

        assertThat(thumbprint)
                .isNotBlank()
                .isEqualTo(DpopProofVerifier.thumbprint(publicJwk));
    }

    @Test
    void wrongHttpMethodIsRejected() {
        String proof = proof(JWSAlgorithm.RS256, publicJwk, "GET", TOKEN_URI, NOW, "jti-1");

        assertInvalidProof(proof, "POST", TOKEN_URI, "method");
    }

    @Test
    void wrongHttpUriIsRejected() {
        String proof = proof(JWSAlgorithm.RS256, publicJwk, "POST",
                "https://other.example/apis/brainid.tolim.cn/v1alpha1/authz/oauth/v20/token", NOW, "jti-1");

        assertInvalidProof(proof, "POST", TOKEN_URI, "URI");
    }

    @Test
    void unsupportedAlgorithmIsRejected() {
        String proof = proof(JWSAlgorithm.HS256, publicJwk, "POST", TOKEN_URI, NOW, "jti-1");

        assertInvalidProof(proof, "POST", TOKEN_URI, "algorithm");
    }

    @Test
    void proofWithoutJwkIsRejected() {
        String proof = proof(JWSAlgorithm.RS256, null, "POST", TOKEN_URI, NOW, "jti-1");

        assertInvalidProof(proof, "POST", TOKEN_URI, "RSA public key");
    }

    @Test
    void staleProofIsRejected() {
        String proof = proof(JWSAlgorithm.RS256, publicJwk, "POST", TOKEN_URI,
                NOW.minusSeconds(301), "jti-1");

        assertInvalidProof(proof, "POST", TOKEN_URI, "time window");
    }

    @Test
    void replayedJtiIsRejected() {
        String proof = proof(JWSAlgorithm.RS256, publicJwk, "POST", TOKEN_URI, NOW, "jti-replay");
        verifier.verify(proof, "POST", TOKEN_URI);

        assertInvalidProof(proof, "POST", TOKEN_URI, "already used");
    }

    private void assertInvalidProof(String proof, String method, String uri, String message) {
        assertThatThrownBy(() -> verifier.verify(proof, method, uri))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining(message)
                .hasFieldOrPropertyWithValue("code", "INVALID_DPOP_PROOF");
    }

    private String proof(JWSAlgorithm algorithm, RSAKey jwk, String htm, String htu,
                         Instant issuedAt, String jti) {
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .issueTime(Date.from(issuedAt))
                .jwtID(jti)
                .claim("htm", htm)
                .claim("htu", htu)
                .build();
        JWSHeader.Builder header = new JWSHeader.Builder(algorithm)
                .type(new JOSEObjectType("dpop+jwt"));
        if (jwk != null) {
            header.jwk(jwk);
        }
        SignedJWT jwt = new SignedJWT(header.build(), claims);
        try {
            jwt.sign(new FixedAlgorithmSigner(signer, algorithm));
        } catch (Exception e) {
            throw new IllegalStateException("Failed to sign the DPoP proof", e);
        }
        return jwt.serialize();
    }

    private static String resource(String path) {
        try (InputStream input = DpopProofVerifierTest.class.getClassLoader().getResourceAsStream(path)) {
            if (input == null) {
                throw new IllegalStateException("Missing test resource: " + path);
            }
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static final class FixedAlgorithmSigner implements JWSSigner {

        private final OAuthRsaSigner delegate;
        private final JWSAlgorithm algorithm;
        private final com.nimbusds.jose.jca.JCAContext jcaContext =
                new com.nimbusds.jose.jca.JCAContext();

        private FixedAlgorithmSigner(OAuthRsaSigner delegate, JWSAlgorithm algorithm) {
            this.delegate = delegate;
            this.algorithm = algorithm;
        }

        @Override
        public Set<JWSAlgorithm> supportedJWSAlgorithms() {
            return Set.of(algorithm);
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