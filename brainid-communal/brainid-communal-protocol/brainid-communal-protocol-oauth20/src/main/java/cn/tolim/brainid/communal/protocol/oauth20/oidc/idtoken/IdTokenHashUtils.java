package cn.tolim.brainid.communal.protocol.oauth20.oidc.idtoken;

import cn.tolim.brainid.communal.crypto.CryptoFacade;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.util.Base64URL;
import com.nimbusds.jwt.JWT;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

public class IdTokenHashUtils {

    public static Base64URL getCodeHash(JWSAlgorithm signingAlg, String code) {
        return getHash(signingAlg, code.getBytes(StandardCharsets.UTF_8));
    }

    public static Base64URL getAccessTokenHash(JWSAlgorithm signingAlg, JWT jwt) {

        byte[] tokenBytes = jwt.serialize().getBytes(StandardCharsets.UTF_8);

        return getHash(signingAlg, tokenBytes);

    }

    public static Base64URL getHash(JWSAlgorithm signingAlg, byte[] bytes) {

        String hashAlg;

        if (signingAlg.equals(JWSAlgorithm.HS256) || signingAlg.equals(JWSAlgorithm.ES256) || signingAlg.equals(JWSAlgorithm.RS256)) {
            hashAlg = "SHA-256";
        } else if (signingAlg.equals(JWSAlgorithm.ES384) || signingAlg.equals(JWSAlgorithm.HS384) || signingAlg.equals(JWSAlgorithm.RS384)) {
            hashAlg = "SHA-384";
        } else if (signingAlg.equals(JWSAlgorithm.ES512) || signingAlg.equals(JWSAlgorithm.HS512) || signingAlg.equals(JWSAlgorithm.RS512)) {
            hashAlg = "SHA-512";
        } else {
            throw new IllegalArgumentException("Unsupported ID token signing algorithm: " + signingAlg);
        }

        byte[] hashBytes = CryptoFacade.digest(hashAlg, bytes);
        byte[] hashBytesLeftHalf = Arrays.copyOf(hashBytes, hashBytes.length / 2);
        return Base64URL.encode(hashBytesLeftHalf);
    }

}
