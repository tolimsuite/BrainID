package cn.tolim.brainid.communal.protocol.oauth20.dpop;

import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.crypto.password.DigestUtils;
import cn.tolim.brainid.communal.protocol.oauth20.common.OAuth2Constants;
import cn.tolim.brainid.communal.protocol.oauth20.jwt.crypto.sign.InvalidSignatureException;
import cn.tolim.brainid.communal.protocol.oauth20.jwt.crypto.sign.RsaVerifier;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.URISyntaxException;
import java.text.ParseException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;

@Component
public class DpopProofVerifier {

    private static final String INVALID_PROOF = "INVALID_DPOP_PROOF";

    private static final String HTTP_METHOD_CLAIM = "htm";

    private static final String HTTP_URI_CLAIM = "htu";

    private final DpopReplayGuard replayGuard;

    private final Clock clock;

    @Autowired
    public DpopProofVerifier(DpopReplayGuard replayGuard) {
        this(replayGuard, Clock.systemUTC());
    }

    DpopProofVerifier(DpopReplayGuard replayGuard, Clock clock) {
        this.replayGuard = replayGuard;
        this.clock = clock;
    }

    public String verify(String proof, String httpMethod, String absoluteUri) {
        if (StringUtils.isBlank(proof)) {
            throw invalid("A DPoP proof is required", null);
        }
        SignedJWT jwt;
        try {
            jwt = SignedJWT.parse(proof);
        } catch (ParseException e) {
            throw invalid("The DPoP proof is not a signed JWT", e);
        }
        JWSHeader header = jwt.getHeader();
        if (header.getType() == null
                || !OAuth2Constants.DPOP.PROOF_TYPE.equalsIgnoreCase(header.getType().getType())) {
            throw invalid("The DPoP proof type must be dpop+jwt", null);
        }
        JWK jwk = header.getJWK();
        if (!(jwk instanceof RSAKey rsaKey)) {
            throw invalid("The DPoP proof must embed an RSA public key", null);
        }
        String algorithm = canonicalAlgorithm(header.getAlgorithm() == null
                ? null : header.getAlgorithm().getName());
        JWTClaimsSet claims = claims(jwt);
        if (!httpMethod.equalsIgnoreCase(stringClaim(claims, HTTP_METHOD_CLAIM))) {
            throw invalid("The DPoP proof method does not match the request method", null);
        }
        if (!sameResource(stringClaim(claims, HTTP_URI_CLAIM), absoluteUri)) {
            throw invalid("The DPoP proof URI does not match the request URI", null);
        }
        Instant now = clock.instant();
        Date issuedAt = claims.getIssueTime();
        if (issuedAt == null
                || Math.abs(Duration.between(issuedAt.toInstant(), now).toSeconds())
                > OAuth2Constants.DPOP.PROOF_LIFETIME_SECONDS) {
            throw invalid("The DPoP proof is outside the allowed time window", null);
        }
        String jti = claims.getJWTID();
        if (StringUtils.isBlank(jti)) {
            throw invalid("The DPoP proof has no jti claim", null);
        }
        verifySignature(jwt, rsaKey, algorithm);
        if (!replayGuard.register(jti, now)) {
            throw invalid("The DPoP proof was already used", null);
        }
        return thumbprint(rsaKey);
    }

    public static String thumbprint(RSAKey rsaKey) {
        String canonical = "{\"e\":\"" + rsaKey.getPublicExponent() + "\",\"kty\":\"RSA\",\"n\":\"" + rsaKey.getModulus() + "\"}";
        return DigestUtils.digestBase64Url(canonical, "SHA-256");
    }

    private void verifySignature(SignedJWT jwt, RSAKey rsaKey, String algorithm) {
        byte[] encodedKey;
        try {
            encodedKey = rsaKey.toRSAPublicKey().getEncoded();
        } catch (JOSEException e) {
            throw invalid("The DPoP proof key cannot be used", e);
        }
        byte[] signature = jwt.getSignature().decode();
        try {
            new RsaVerifier(encodedKey, algorithm).verify(jwt.getSigningInput(), signature);
        } catch (InvalidSignatureException e) {
            throw invalid("The DPoP proof signature is not valid", e);
        }
    }

    private static JWTClaimsSet claims(SignedJWT jwt) {
        try {
            return jwt.getJWTClaimsSet();
        } catch (ParseException e) {
            throw invalid("The DPoP proof claims cannot be read", e);
        }
    }

    private static String stringClaim(JWTClaimsSet claims, String name) {
        try {
            return claims.getStringClaim(name);
        } catch (ParseException e) {
            throw invalid("The DPoP proof claim " + name + " is not a string", e);
        }
    }

    private static String canonicalAlgorithm(String algorithm) {
        if (algorithm == null) {
            throw invalid("The DPoP proof has no algorithm", null);
        }
        return switch (algorithm.toUpperCase(java.util.Locale.ROOT)) {
            case "RS256", "RS384", "RS512" -> algorithm.toUpperCase(java.util.Locale.ROOT);
            default -> throw invalid("The DPoP proof algorithm is not supported: " + algorithm, null);
        };
    }

    private static boolean sameResource(String claimedUri, String absoluteUri) {
        if (StringUtils.isBlank(claimedUri)) {
            return false;
        }
        URI claimed = parse(claimedUri);
        URI actual = parse(absoluteUri);
        return claimed != null
                && actual != null
                && StringUtils.equalsIgnoreCase(claimed.getScheme(), actual.getScheme())
                && StringUtils.equalsIgnoreCase(claimed.getHost(), actual.getHost())
                && effectivePort(claimed) == effectivePort(actual)
                && StringUtils.equals(claimed.getPath(), actual.getPath());
    }

    private static URI parse(String value) {
        try {
            return new URI(value);
        } catch (URISyntaxException e) {
            return null;
        }
    }

    private static int effectivePort(URI uri) {
        if (uri.getPort() != -1) {
            return uri.getPort();
        }
        return "https".equalsIgnoreCase(uri.getScheme()) ? 443 : 80;
    }

    private static ValidationException invalid(String message, Throwable cause) {
        return cause == null
                ? new ValidationException(INVALID_PROOF, message)
                : new ValidationException(INVALID_PROOF, message, cause);
    }
}