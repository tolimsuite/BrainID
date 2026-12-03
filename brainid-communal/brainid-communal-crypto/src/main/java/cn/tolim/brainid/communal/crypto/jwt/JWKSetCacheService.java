package cn.tolim.brainid.communal.crypto.jwt;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.jwk.JWKSet;

import java.io.IOException;
import java.net.URI;
import java.security.NoSuchAlgorithmException;
import java.security.spec.InvalidKeySpecException;
import java.text.ParseException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class JWKSetCacheService {

    private static final int CONNECT_TIMEOUT_MILLIS = 5_000;
    private static final int READ_TIMEOUT_MILLIS = 5_000;
    private static final int SIZE_LIMIT_BYTES = 1_048_576;

    private final Map<String, JwtSigningAndValidationService> validators =
            new ConcurrentHashMap<>();
    private final Map<String, JwtEncryptionAndDecryptionService> encrypters =
            new ConcurrentHashMap<>();

    public JWKSetCacheService() {
    }

    private static JWKSet loadJwkSet(String jwksUri) throws IOException, ParseException {
        return JWKSet.load(URI.create(jwksUri).toURL(), CONNECT_TIMEOUT_MILLIS,
                READ_TIMEOUT_MILLIS, SIZE_LIMIT_BYTES);
    }

    private static void requireJwksUri(String jwksUri) {
        if (jwksUri == null || jwksUri.isBlank()) {
            throw new IllegalArgumentException("JWKS URI must not be blank");
        }
    }

    public JwtSigningAndValidationService getValidator(String jwksUri) {
        requireJwksUri(jwksUri);
        return validators.computeIfAbsent(jwksUri, this::createValidator);
    }

    public JwtEncryptionAndDecryptionService getEncrypter(String jwksUri) {
        requireJwksUri(jwksUri);
        return encrypters.computeIfAbsent(jwksUri, this::createEncrypter);
    }

    private JwtSigningAndValidationService createValidator(String jwksUri) {
        try {
            return new DefaultJwtSigningAndValidationService(
                    JwtKeySets.index(loadJwkSet(jwksUri).getKeys(), null));
        } catch (IOException | ParseException | JOSEException | NoSuchAlgorithmException
                 | InvalidKeySpecException | RuntimeException e) {
            throw new IllegalArgumentException("JWKS could not be loaded from " + jwksUri, e);
        }
    }

    private JwtEncryptionAndDecryptionService createEncrypter(String jwksUri) {
        try {
            return new DefaultJwtEncryptionAndDecryptionService(
                    JwtKeySets.index(loadJwkSet(jwksUri).getKeys(), null));
        } catch (IOException | ParseException | JOSEException | NoSuchAlgorithmException
                 | InvalidKeySpecException | RuntimeException e) {
            throw new IllegalArgumentException("JWKS could not be loaded from " + jwksUri, e);
        }
    }
}
