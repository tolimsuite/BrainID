package cn.tolim.brainid.communal.crypto.jwt;

import cn.tolim.brainid.communal.crypto.CryptoFacade;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.OctetSequenceKey;
import com.nimbusds.jose.util.Base64URL;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtCacheServicesTest {

    private static JWTClaimsSet claims() {
        return new JWTClaimsSet.Builder()
                .subject("alice")
                .expirationTime(new Date(System.currentTimeMillis() + 60_000))
                .build();
    }

    @Test
    void symmetricCacheReturnsReusableValidator() throws Exception {
        SymmetricCacheService cache = new SymmetricCacheService();
        JwtSigningAndValidationService validator =
                cache.getSymmetricValidtor("client-secret-value");

        SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS512), claims());
        validator.signJwt(jwt);

        assertTrue(validator.validateSignature(SignedJWT.parse(jwt.serialize())));
        assertSame(validator, cache.getSymmetricValidtor("client-secret-value"));
    }

    @Test
    void jwkSetCacheLoadsValidatorFromUri() throws Exception {
        OctetSequenceKey key = new OctetSequenceKey.Builder(
                Base64URL.encode(CryptoFacade.randomBytes(64)))
                .keyID("file-key")
                .algorithm(JWSAlgorithm.HS512)
                .build();
        Path jwks = Files.createTempFile("brainid-jwks", ".json");
        try {
            Files.writeString(jwks, new JWKSet(key).toString(false));
            JWKSetCacheService cache = new JWKSetCacheService();
            JwtSigningAndValidationService validator =
                    cache.getValidator(jwks.toUri().toString());
            SignedJWT jwt = new SignedJWT(
                    new JWSHeader.Builder(JWSAlgorithm.HS512).keyID("file-key").build(), claims());
            validator.signJwt(jwt);

            assertTrue(validator.validateSignature(SignedJWT.parse(jwt.serialize())));
        } finally {
            Files.deleteIfExists(jwks);
        }
    }
}
