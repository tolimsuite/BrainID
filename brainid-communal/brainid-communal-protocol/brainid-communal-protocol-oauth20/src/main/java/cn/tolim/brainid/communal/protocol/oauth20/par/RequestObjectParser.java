package cn.tolim.brainid.communal.protocol.oauth20.par;

import cn.tolim.brainid.communal.core.config.ApplicationConfig;
import cn.tolim.brainid.communal.data.apps.entity.ClientDetails;
import cn.tolim.brainid.communal.protocol.oauth20.common.OAuth2Constants;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.InvalidRequestException;
import cn.tolim.brainid.communal.protocol.oauth20.jwt.crypto.sign.InvalidSignatureException;
import cn.tolim.brainid.communal.protocol.oauth20.jwt.crypto.sign.RsaVerifier;
import cn.tolim.brainid.communal.protocol.oauth20.provider.ClientDetailsService;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import java.text.ParseException;
import java.time.Clock;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Component
public class RequestObjectParser {

    private static final String JWKS_INFORMATION = "jwks";

    private static final Set<String> REQUEST_CLAIMS = Set.of(
            OAuth2Constants.PARAMETER.CLIENT_ID,
            OAuth2Constants.PARAMETER.REDIRECT_URI,
            OAuth2Constants.PARAMETER.RESPONSE_TYPE,
            OAuth2Constants.PARAMETER.SCOPE,
            OAuth2Constants.PARAMETER.STATE,
            "response_mode",
            "nonce",
            "prompt",
            "login_hint",
            "max_age",
            "ui_locales",
            "acr_values",
            OAuth2Constants.PARAMETER.CODE_CHALLENGE,
            OAuth2Constants.PARAMETER.CODE_CHALLENGE_METHOD);

    private final ClientDetailsService clientDetailsService;

    private final ApplicationConfig applicationConfig;

    private final Clock clock;

    @Autowired
    public RequestObjectParser(
            @Qualifier("oauth20JdbcClientDetailsService") ClientDetailsService clientDetailsService,
            @Qualifier("applicationConfig") ApplicationConfig applicationConfig) {
        this(clientDetailsService, applicationConfig, Clock.systemUTC());
    }

    RequestObjectParser(ClientDetailsService clientDetailsService,
                        ApplicationConfig applicationConfig, Clock clock) {
        this.clientDetailsService = clientDetailsService;
        this.applicationConfig = applicationConfig;
        this.clock = clock;
    }

    public Map<String, String> merge(String requestObject, Map<String, String> queryParameters) {
        SignedJWT jwt = parse(requestObject);
        JWTClaimsSet claims = claims(jwt);
        String clientId = stringClaim(claims, OAuth2Constants.PARAMETER.CLIENT_ID);
        if (StringUtils.isBlank(clientId)) {
            throw new InvalidRequestException("The request object has no client_id claim");
        }
        String requestedClientId = queryParameters.get(OAuth2Constants.PARAMETER.CLIENT_ID);
        if (StringUtils.isNotBlank(requestedClientId) && !clientId.equals(requestedClientId)) {
            throw new InvalidRequestException("The request object client does not match the request client");
        }
        ClientDetails client = clientDetailsService.loadClientByClientId(clientId, true);
        validateClaims(jwt, claims, clientId, client);
        return mergeClaims(claims, queryParameters);
    }

    private SignedJWT parse(String requestObject) {
        if (StringUtils.isBlank(requestObject)) {
            throw new InvalidRequestException("The request object is missing");
        }
        try {
            return SignedJWT.parse(requestObject);
        } catch (ParseException e) {
            throw new InvalidRequestException("The request object is not a signed JWT", e);
        }
    }

    private JWTClaimsSet claims(SignedJWT jwt) {
        try {
            return jwt.getJWTClaimsSet();
        } catch (ParseException e) {
            throw new InvalidRequestException("The request object claims cannot be read", e);
        }
    }

    private static String stringClaim(JWTClaimsSet claims, String name) {
        try {
            return claims.getStringClaim(name);
        } catch (ParseException e) {
            throw new InvalidRequestException("The request object claim " + name + " is not a string", e);
        }
    }

    private void validateClaims(SignedJWT jwt, JWTClaimsSet claims, String clientId, ClientDetails client) {
        JWSHeader header = jwt.getHeader();
        JOSEObjectType type = header.getType();
        if (type != null
                && !"JWT".equalsIgnoreCase(type.getType())
                && !"oauth-authz-req+jwt".equalsIgnoreCase(type.getType())) {
            throw new InvalidRequestException("The request object type is not supported");
        }
        if (!clientId.equals(claims.getIssuer())) {
            throw new InvalidRequestException("The request object issuer is not the client");
        }
        String issuer = StringUtils.defaultIfBlank(client.getIssuer(), applicationConfig.getAuthzUri());
        List<String> audience = claims.getAudience();
        if (audience == null
                || audience.stream().noneMatch(value -> value.equals(issuer) || value.equals(clientId))) {
            throw new InvalidRequestException("The request object audience is not this provider");
        }
        Date expiration = claims.getExpirationTime();
        if (expiration == null || !expiration.toInstant().isAfter(clock.instant())) {
            throw new InvalidRequestException("The request object has expired");
        }
        Date notBefore = claims.getNotBeforeTime();
        if (notBefore != null && notBefore.toInstant().isAfter(clock.instant())) {
            throw new InvalidRequestException("The request object is not yet valid");
        }
        verifySignature(jwt, header, client);
    }

    private void verifySignature(SignedJWT jwt, JWSHeader header, ClientDetails client) {
        if (header.getAlgorithm() == null) {
            throw new InvalidRequestException("The request object has no signature algorithm");
        }
        String algorithm = header.getAlgorithm().getName().toUpperCase(Locale.ROOT);
        if (!Set.of("RS256", "RS384", "RS512").contains(algorithm)) {
            throw new InvalidRequestException("The request object algorithm is not supported: " + algorithm);
        }
        RsaVerifier verifier = verifier(client, header, algorithm);
        try {
            verifier.verify(jwt.getSigningInput(), jwt.getSignature().decode());
        } catch (InvalidSignatureException e) {
            throw new InvalidRequestException("The request object signature is not valid", e);
        }
    }

    private RsaVerifier verifier(ClientDetails client, JWSHeader header, String algorithm) {
        Object keys = client.getAdditionalInformation().get(JWKS_INFORMATION);
        if (keys != null) {
            JWKSet keySet = keySet(keys);
            JWK jwk = header.getKeyID() == null ? null : keySet.getKeyByKeyId(header.getKeyID());
            if (jwk == null && keySet.getKeys().size() == 1) {
                jwk = keySet.getKeys().get(0);
            }
            if (!(jwk instanceof RSAKey rsaKey)) {
                throw new InvalidRequestException("The client has no usable request object signing key");
            }
            try {
                return new RsaVerifier(rsaKey.toRSAPublicKey().getEncoded(), algorithm);
            } catch (JOSEException e) {
                throw new InvalidRequestException("The client request object signing key is not usable", e);
            }
        }
        if (StringUtils.isBlank(client.getSignatureKey())) {
            throw new InvalidRequestException("The client has no registered request object signing key");
        }
        return new RsaVerifier(client.getSignatureKey(), algorithm);
    }

    private static JWKSet keySet(Object keys) {
        try {
            if (keys instanceof String json) {
                return JWKSet.parse(json);
            }
            if (keys instanceof Map<?, ?> json) {
                @SuppressWarnings("unchecked")
                Map<String, Object> values = (Map<String, Object>) json;
                return JWKSet.parse(values);
            }
        } catch (ParseException e) {
            throw new InvalidRequestException("The client request object key set is not valid", e);
        }
        throw new InvalidRequestException("The client request object key set is not valid");
    }

    private static Map<String, String> mergeClaims(JWTClaimsSet claims, Map<String, String> queryParameters) {
        Map<String, String> merged = new LinkedHashMap<>(queryParameters);
        for (String claim : REQUEST_CLAIMS) {
            String value = claimValue(claims, claim);
            if (value == null) {
                continue;
            }
            String existing = merged.get(claim);
            if (existing != null && !existing.equals(value)) {
                throw new InvalidRequestException(
                        "The request object conflicts with the request parameter " + claim);
            }
            merged.put(claim, value);
        }
        return merged;
    }

    private static String claimValue(JWTClaimsSet claims, String claim) {
        Object value = claims.getClaim(claim);
        if (value == null) {
            return null;
        }
        if (value instanceof List<?> list) {
            return String.join(" ", list.stream().map(String::valueOf).toList());
        }
        return String.valueOf(value);
    }
}