package cn.tolim.brainid.communal.crypto.jose;

import cn.tolim.brainid.communal.crypto.CryptoUnavailableException;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.jwk.ECKey;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.RSAKey;

import java.util.Locale;

public final class PublicJwks {

    private static final String SIGNATURE_USE = "sig";

    private PublicJwks() {
    }

    public static PublicJwk publicJwk(String publicKeyPem, String keyId, String algorithm) {
        String canonical = canonicalAlgorithm(algorithm);
        JWK jwk = parse(publicKeyPem);
        String thumbprint = thumbprint(jwk);
        if (canonical.startsWith("RS")) {
            if (!(jwk instanceof RSAKey rsaKey)) {
                throw new IllegalStateException(
                        "Stored public key is not an RSA key for " + canonical);
            }
            return new PublicJwk("RSA", SIGNATURE_USE, keyId, canonical, null,
                    rsaKey.getModulus().toString(), rsaKey.getPublicExponent().toString(),
                    null, null, thumbprint);
        }
        if (!(jwk instanceof ECKey ecKey)) {
            throw new IllegalStateException("Stored public key is not an EC key for " + canonical);
        }
        return new PublicJwk("EC", SIGNATURE_USE, keyId, canonical, ecKey.getCurve().getName(),
                null, null, ecKey.getX().toString(), ecKey.getY().toString(), thumbprint);
    }

    public static String fingerprint(String publicKeyPem) {
        return thumbprint(parse(publicKeyPem));
    }

    private static String thumbprint(JWK jwk) {
        try {
            return jwk.computeThumbprint().toString();
        } catch (JOSEException e) {
            throw new IllegalStateException("Public key thumbprint could not be computed", e);
        }
    }

    private static JWK parse(String publicKeyPem) {
        try {
            return JWK.parseFromPEMEncodedObjects(publicKeyPem);
        } catch (JOSEException e) {
            throw new IllegalStateException("Public key is not a usable PEM-encoded RSA or EC key",
                    e);
        }
    }

    private static String canonicalAlgorithm(String algorithm) {
        if (algorithm == null) {
            throw new IllegalArgumentException("Signing key algorithm must not be null");
        }
        String normalized = algorithm.trim().toUpperCase(Locale.ROOT);
        return switch (normalized) {
            case "RS256", "RS384", "RS512", "ES256" -> normalized;
            default -> throw new CryptoUnavailableException(
                    "Unsupported signing key algorithm: " + algorithm);
        };
    }

    public record PublicJwk(String kty, String use, String kid, String alg, String crv,
                            String n, String e, String x, String y, String fingerprint) {
    }
}