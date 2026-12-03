package cn.tolim.brainid.communal.crypto.jwt;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.OctetSequenceKey;
import com.nimbusds.jose.util.Base64URL;

import java.nio.charset.StandardCharsets;
import java.security.NoSuchAlgorithmException;
import java.security.spec.InvalidKeySpecException;
import java.util.Map;

public class SymmetricSigningAndValidationServiceBuilder {

    public static final String SYMMETRIC_KEY = "SYMMETRIC-KEY";

    public SymmetricSigningAndValidationServiceBuilder() {
    }

    public JwtSigningAndValidationService serviceBuilder(String sharedSecret) {
        if (sharedSecret == null || sharedSecret.isBlank()) {
            throw new IllegalArgumentException("Shared secret must not be blank");
        }
        JWK key = new OctetSequenceKey.Builder(Base64URL.encode(
                sharedSecret.getBytes(StandardCharsets.UTF_8)))
                .keyID(SYMMETRIC_KEY)
                .algorithm(JWSAlgorithm.HS512)
                .build();
        try {
            DefaultJwtSigningAndValidationService service =
                    new DefaultJwtSigningAndValidationService(Map.of(SYMMETRIC_KEY, key));
            service.setDefaultSignerKeyId(SYMMETRIC_KEY);
            service.setDefaultSigningAlgorithmName(JWSAlgorithm.HS512.getName());
            return service;
        } catch (NoSuchAlgorithmException | InvalidKeySpecException | JOSEException e) {
            throw new IllegalStateException("Symmetric signing service could not be created", e);
        }
    }
}
