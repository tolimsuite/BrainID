package cn.tolim.brainid.communal.crypto.jwt;

import cn.tolim.brainid.communal.crypto.CryptoFacade;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.OctetSequenceKey;
import com.nimbusds.jose.util.Base64URL;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OidcIdTokenTest {

    @Test
    void idTokenSignsParsesVerifiesAndKeepsClaims() throws Exception {
        byte[] secret = CryptoFacade.randomBytes(64);
        JWK signingKey = new OctetSequenceKey.Builder(Base64URL.encode(secret))
                .keyID("oidc-signing")
                .algorithm(JWSAlgorithm.HS512)
                .build();
        DefaultJwtSigningAndValidationService service =
                new DefaultJwtSigningAndValidationService(Map.of("oidc-signing", signingKey));
        Date issuedAt = Date.from(Instant.now().minusSeconds(5));
        Date expiresAt = Date.from(Instant.now().plusSeconds(300));
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .issuer("https://issuer.brainid.test")
                .subject("alice")
                .audience("client-1")
                .issueTime(issuedAt)
                .expirationTime(expiresAt)
                .claim("email", "alice@example.com")
                .build();

        SignedJWT jwt = new SignedJWT(
                new JWSHeader.Builder(JWSAlgorithm.HS512).keyID("oidc-signing").build(), claims);
        service.signJwt(jwt);
        SignedJWT parsed = SignedJWT.parse(jwt.serialize());

        assertTrue(service.validateSignature(parsed));
        assertEquals("https://issuer.brainid.test", parsed.getJWTClaimsSet().getIssuer());
        assertEquals("alice", parsed.getJWTClaimsSet().getSubject());
        assertEquals(List.of("client-1"), parsed.getJWTClaimsSet().getAudience());
        assertEquals("alice@example.com", parsed.getJWTClaimsSet().getStringClaim("email"));
    }
}
