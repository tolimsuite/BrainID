package cn.tolim.brainid.sso.federation.oidc;

import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.crypto.jwt.DefaultJwtSigningAndValidationService;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Date;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OidcIdTokenVerifierTest {

    private static final Instant NOW = Instant.parse("2026-06-01T00:00:00Z");
    private static final String KEY_ID = "kid-1";

    private RSAKey signingKey;

    private DefaultJwtSigningAndValidationService signer;

    private OidcIdTokenVerifier verifier;

    private FederationOidcIdp idp;

    @BeforeEach
    void setUp() throws Exception {
        signingKey = new RSAKeyGenerator(2048).keyID(KEY_ID).generate();
        signer = new DefaultJwtSigningAndValidationService(Map.of(KEY_ID, signingKey));
        signer.setDefaultSignerKeyId(KEY_ID);
        verifier = new OidcIdTokenVerifier(Clock.fixed(NOW, ZoneOffset.UTC));
        idp = new FederationOidcIdp("idp-1", "inst-1", "https://idp.example.test", "client-1",
                "client-secret", "openid profile email",
                "https://idp.example.test/authorize", "https://idp.example.test/token",
                "https://idp.example.test/userinfo", "https://idp.example.test/jwks", null,
                true);
    }

    @Test
    void acceptsATokenSignedByTheConfiguredKeySet() throws Exception {
        String jwks = jwks(signingKey);

        Map<String, Object> claims = verifier.verify(idp,
                token(signer, "nonce-1", NOW.plusSeconds(300), "https://idp.example.test",
                        "client-1"), "nonce-1", jwks);

        assertThat(claims).containsEntry("sub", "subject-1").containsEntry("nonce", "nonce-1");
    }

    @Test
    void rejectsATokenSignedByAnotherKey() throws Exception {
        RSAKey otherKey = new RSAKeyGenerator(2048).keyID(KEY_ID).generate();
        DefaultJwtSigningAndValidationService otherSigner =
                new DefaultJwtSigningAndValidationService(Map.of(KEY_ID, otherKey));

        assertInvalidToken(() -> verifier.verify(idp,
                token(otherSigner, "nonce-1", NOW.plusSeconds(300), "https://idp.example.test",
                        "client-1"), "nonce-1", jwks(signingKey)));
    }

    @Test
    void rejectsAnIssuerMismatch() throws Exception {
        assertInvalidToken(() -> verifier.verify(idp,
                token(signer, "nonce-1", NOW.plusSeconds(300), "https://other.example.test",
                        "client-1"), "nonce-1", jwks(signingKey)));
    }

    @Test
    void rejectsAnAudienceMismatch() throws Exception {
        assertInvalidToken(() -> verifier.verify(idp,
                token(signer, "nonce-1", NOW.plusSeconds(300), "https://idp.example.test",
                        "client-2"), "nonce-1", jwks(signingKey)));
    }

    @Test
    void rejectsAnExpiredToken() throws Exception {
        assertInvalidToken(() -> verifier.verify(idp,
                token(signer, "nonce-1", NOW.minusSeconds(120), "https://idp.example.test",
                        "client-1"), "nonce-1", jwks(signingKey)));
    }

    @Test
    void rejectsANonceReplay() throws Exception {
        assertInvalidToken(() -> verifier.verify(idp,
                token(signer, "nonce-1", NOW.plusSeconds(300), "https://idp.example.test",
                        "client-1"), "nonce-2", jwks(signingKey)));
    }

    @Test
    void rejectsAnUnparseableToken() {
        assertInvalidToken(() -> verifier.verify(idp, "not-a-token", "nonce-1",
                jwks(signingKey)));
    }

    @Test
    void rejectsAnUnusableKeySet() throws Exception {
        assertThatThrownBy(() -> verifier.verify(idp,
                token(signer, "nonce-1", NOW.plusSeconds(300), "https://idp.example.test",
                        "client-1"), "nonce-1", "{\"keys\":[]}"))
                .isInstanceOfSatisfying(ValidationException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("OIDC_JWKS_INVALID"));
    }

    private static void assertInvalidToken(ThrowingCall call) {
        assertThatThrownBy(call::run)
                .isInstanceOfSatisfying(ValidationException.class, exception ->
                        assertThat(exception.getCode()).isEqualTo("OIDC_ID_TOKEN_INVALID"));
    }

    private static String token(DefaultJwtSigningAndValidationService signer, String nonce,
                                Instant expiration, String issuer, String audience)
            throws Exception {
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .issuer(issuer)
                .subject("subject-1")
                .audience(audience)
                .claim("nonce", nonce)
                .issueTime(Date.from(NOW))
                .expirationTime(Date.from(expiration))
                .build();
        SignedJWT jwt = new SignedJWT(
                new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(KEY_ID).build(), claims);
        signer.signJwt(jwt, JWSAlgorithm.RS256);
        return jwt.serialize();
    }

    private static String jwks(RSAKey key) {
        return new JWKSet(List.of(key.toPublicJWK())).toString();
    }

    @FunctionalInterface
    private interface ThrowingCall {
        void run() throws Exception;
    }
}