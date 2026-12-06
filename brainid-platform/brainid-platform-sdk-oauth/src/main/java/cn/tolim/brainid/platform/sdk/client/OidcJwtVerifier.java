package cn.tolim.brainid.platform.sdk.client;

import cn.tolim.brainid.platform.sdk.oidc.model.OidcConfiguration;
import cn.tolim.brainid.platform.sdk.oidc.model.OidcIdToken;
import cn.tolim.brainid.platform.sdk.oidc.model.OidcUserInfo;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSVerifier;
import com.nimbusds.jose.crypto.ECDSAVerifier;
import com.nimbusds.jose.crypto.RSASSAVerifier;
import com.nimbusds.jose.jwk.ECKey;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;

import java.text.ParseException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Set;

final class OidcJwtVerifier {

    private static final Set<String> DEFAULT_ALGORITHMS = Set.of(
            "RS256", "RS384", "RS512",
            "PS256", "PS384", "PS512",
            "ES256", "ES384", "ES512");

    private final OidcJwksProvider jwksProvider;
    private final OidcConfiguration configuration;
    private final String clientId;
    private final Clock clock;
    private final Duration clockSkew;
    private final Set<String> allowedAlgorithms;

    OidcJwtVerifier(
            OidcJwksProvider jwksProvider,
            OidcConfiguration configuration,
            String clientId,
            Clock clock,
            Duration clockSkew) {
        this.jwksProvider = jwksProvider;
        this.configuration = configuration;
        this.clientId = clientId;
        this.clock = clock;
        this.clockSkew = clockSkew;
        Set<String> configured = configuration.idTokenSigningAlgValuesSupported();
        this.allowedAlgorithms = configured.isEmpty() ? DEFAULT_ALGORITHMS : configured;
    }

    OidcIdToken verifyIdToken(String idToken, String expectedNonce) {
        JWTClaimsSet claims = verify(idToken, expectedNonce, true);
        return new OidcIdToken(
                claims.getSubject(),
                claims.getIssuer(),
                claims.getAudience(),
                claims.getExpirationTime().toInstant(),
                claims.getIssueTime().toInstant(),
                stringClaim(claims, "nonce"),
                claims.getClaims());
    }

    OidcUserInfo verifyUserInfo(String userInfoJwt) {
        JWTClaimsSet claims = verify(userInfoJwt, null, false);
        return new OidcUserInfo(claims.getClaims());
    }

    private JWTClaimsSet verify(
            String token, String expectedNonce, boolean requireIssuer) {
        if (token == null || token.isBlank()) {
            throw BrainIdOidcException.protocol("OIDC token is required", null);
        }
        if (token.chars().filter(character -> character == '.').count() == 4) {
            throw BrainIdOidcException.protocol(
                    "Encrypted OIDC tokens are not supported", null);
        }

        SignedJWT signedJwt;
        try {
            signedJwt = SignedJWT.parse(token);
        } catch (ParseException exception) {
            throw BrainIdOidcException.protocol("OIDC token is invalid", exception);
        }

        JWSAlgorithm algorithm = signedJwt.getHeader().getAlgorithm();
        if (algorithm == null || !allowedAlgorithms.contains(algorithm.getName())) {
            throw BrainIdOidcException.protocol(
                    "OIDC token algorithm is not allowed", null);
        }

        List<JWK> candidates = jwksProvider.candidates(
                signedJwt.getHeader().getKeyID(), algorithm);
        boolean verified = false;
        JOSEException failure = null;
        for (JWK key : candidates) {
            try {
                JWSVerifier verifier;
                if (key instanceof RSAKey rsaKey) {
                    verifier = new RSASSAVerifier(rsaKey.toRSAPublicKey());
                } else if (key instanceof ECKey ecKey) {
                    verifier = new ECDSAVerifier(ecKey.toECPublicKey());
                } else {
                    continue;
                }
                if (signedJwt.verify(verifier)) {
                    verified = true;
                    break;
                }
            } catch (JOSEException exception) {
                failure = exception;
            }
        }
        if (!verified) {
            throw BrainIdOidcException.protocol(
                    "OIDC token signature verification failed", failure);
        }

        JWTClaimsSet claims;
        try {
            claims = signedJwt.getJWTClaimsSet();
        } catch (ParseException exception) {
            throw BrainIdOidcException.protocol("OIDC token claims are invalid", exception);
        }
        validateClaims(claims, expectedNonce, requireIssuer);
        return claims;
    }

    private void validateClaims(
            JWTClaimsSet claims, String expectedNonce, boolean requireIssuer) {
        Instant now = clock.instant();

        Date expiration = claims.getExpirationTime();
        if (expiration == null
                || !now.minus(clockSkew).isBefore(expiration.toInstant())) {
            fail("token is expired or has no expiration");
        }

        Date issuedAt = claims.getIssueTime();
        if (issuedAt == null) {
            if (requireIssuer) {
                fail("token has no issued-at time");
            }
        } else if (issuedAt.toInstant().isAfter(now.plus(clockSkew))) {
            fail("token was issued in the future");
        }

        Date notBefore = claims.getNotBeforeTime();
        if (notBefore != null && notBefore.toInstant().isAfter(now.plus(clockSkew))) {
            fail("token is not valid yet");
        }

        List<String> audience = claims.getAudience();
        if (audience == null || audience.isEmpty() || !audience.contains(clientId)) {
            fail("token audience does not contain the client id");
        }

        if (requireIssuer) {
            String issuer = claims.getIssuer();
            if (issuer == null || !configuration.issuer().toString().equals(issuer)) {
                fail("token issuer does not match the OIDC issuer");
            }
        }

        String authorizedParty = stringClaim(claims, "azp");
        if (authorizedParty != null && !clientId.equals(authorizedParty)) {
            fail("token authorized party does not match the client id");
        }
        if (audience.size() > 1 && authorizedParty == null) {
            fail("token with multiple audiences must contain azp");
        }

        String subject = claims.getSubject();
        if (subject == null || subject.isBlank()) {
            fail("token has no subject");
        }

        if (expectedNonce != null) {
            String nonce = stringClaim(claims, "nonce");
            if (!expectedNonce.equals(nonce)) {
                fail("token nonce does not match");
            }
        }
    }

    private static String stringClaim(JWTClaimsSet claims, String name) {
        try {
            return claims.getStringClaim(name);
        } catch (ParseException exception) {
            throw BrainIdOidcException.protocol(
                    "OIDC token claim is not a string: " + name, exception);
        }
    }

    private static void fail(String message) {
        throw BrainIdOidcException.protocol(
                "OIDC token validation failed: " + message, null);
    }
}
