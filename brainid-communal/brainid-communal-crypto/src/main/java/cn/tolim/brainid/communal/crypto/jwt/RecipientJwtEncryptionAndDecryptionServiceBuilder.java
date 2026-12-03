package cn.tolim.brainid.communal.crypto.jwt;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.jwk.JWKSet;

import java.io.IOException;
import java.net.URI;
import java.text.ParseException;

public class RecipientJwtEncryptionAndDecryptionServiceBuilder {

    private static final int CONNECT_TIMEOUT_MILLIS = 5_000;
    private static final int READ_TIMEOUT_MILLIS = 5_000;
    private static final int SIZE_LIMIT_BYTES = 1_048_576;

    public RecipientJwtEncryptionAndDecryptionServiceBuilder() {
    }

    public JwtEncryptionAndDecryptionService serviceBuilder(String jwksUri) {
        if (jwksUri == null || jwksUri.isBlank()) {
            throw new IllegalArgumentException("JWKS URI must not be blank");
        }
        try {
            JWKSet jwkSet = JWKSet.load(URI.create(jwksUri).toURL(), CONNECT_TIMEOUT_MILLIS,
                    READ_TIMEOUT_MILLIS, SIZE_LIMIT_BYTES);
            return new DefaultJwtEncryptionAndDecryptionService(JwtKeySets.index(
                    jwkSet.getKeys(), null));
        } catch (IOException | ParseException | JOSEException e) {
            throw new IllegalArgumentException("JWKS could not be loaded from " + jwksUri, e);
        } catch (java.security.NoSuchAlgorithmException | java.security.spec.InvalidKeySpecException e) {
            throw new IllegalStateException("JWKS contains unsupported keys", e);
        }
    }
}
