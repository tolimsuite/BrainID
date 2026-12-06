package cn.tolim.brainid.sso.federation.oidc;

import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.crypto.CryptoFacade;
import cn.tolim.brainid.communal.crypto.jwt.DefaultJwtSigningAndValidationService;
import cn.tolim.brainid.communal.crypto.jwt.JwtKeySets;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import java.security.NoSuchAlgorithmException;
import java.security.spec.InvalidKeySpecException;
import java.text.ParseException;
import java.time.Clock;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class OidcIdTokenVerifier {

    private static final long CLOCK_SKEW_SECONDS = 60;

    private final Clock clock;

    public OidcIdTokenVerifier(Clock clock) {
        this.clock = clock;
    }

    public Map<String, Object> verify(FederationOidcIdp idp, String idToken,
                                      String expectedNonce, String jwksJson) {
        SignedJWT jwt = parse(idToken);
        JWTClaimsSet claims = claims(jwt);
        if (!verifier(jwksJson).validateSignature(jwt)
                || !idp.issuer().equals(claims.getIssuer())
                || claims.getAudience() == null
                || !claims.getAudience().contains(idp.clientId())
                || expired(claims.getExpirationTime())
                || !nonceMatches(claims, expectedNonce)
                || StringUtils.isBlank(claims.getSubject())) {
            throw invalidToken(null);
        }
        return new LinkedHashMap<>(claims.getClaims());
    }

    private boolean expired(Date expiration) {
        return expiration == null
                || expiration.toInstant().isBefore(
                clock.instant().minusSeconds(CLOCK_SKEW_SECONDS));
    }

    private static boolean nonceMatches(JWTClaimsSet claims, String expectedNonce) {
        String nonce;
        try {
            nonce = claims.getStringClaim("nonce");
        } catch (ParseException exception) {
            return false;
        }
        return nonce != null && CryptoFacade.constantTimeEquals(expectedNonce, nonce);
    }

    private static DefaultJwtSigningAndValidationService verifier(String jwksJson) {
        try {
            return new DefaultJwtSigningAndValidationService(JwtKeySets.parse(jwksJson, null));
        } catch (IllegalArgumentException | NoSuchAlgorithmException
                 | InvalidKeySpecException | JOSEException exception) {
            throw new ValidationException("OIDC_JWKS_INVALID",
                    "The upstream identity provider key set is not usable", exception);
        }
    }

    private static SignedJWT parse(String idToken) {
        try {
            return SignedJWT.parse(idToken);
        } catch (ParseException exception) {
            throw invalidToken(exception);
        }
    }

    private static JWTClaimsSet claims(SignedJWT jwt) {
        try {
            return jwt.getJWTClaimsSet();
        } catch (ParseException exception) {
            throw invalidToken(exception);
        }
    }

    private static ValidationException invalidToken(Throwable cause) {
        return cause == null
                ? new ValidationException("OIDC_ID_TOKEN_INVALID",
                "The upstream identity token is not valid")
                : new ValidationException("OIDC_ID_TOKEN_INVALID",
                "The upstream identity token is not valid", cause);
    }
}