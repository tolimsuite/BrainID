package cn.tolim.brainid.protocol.oauth2.jwt;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;

import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtEncodingException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

public final class CryptoJwtEncoder implements JwtEncoder {

    private static final String ALGORITHM = "RS256";
    private static final String TYPE = "JWT";

    private final CryptoFacade crypto;
    private final String signingKeyId;
    private final JsonMapper jsonMapper;

    public CryptoJwtEncoder(CryptoFacade crypto, String signingKeyId, JsonMapper jsonMapper) {
        this.crypto = crypto;
        this.signingKeyId = signingKeyId;
        this.jsonMapper = jsonMapper;
    }

    @Override
    public Jwt encode(JwtEncoderParameters parameters) throws JwtEncodingException {
        JwsHeader requestedHeader = parameters.getJwsHeader();
        if (requestedHeader != null && !SignatureAlgorithm.RS256.equals(requestedHeader.getAlgorithm())) {
            throw new JwtEncodingException(
                    "only RS256 is supported but was " + requestedHeader.getAlgorithm().getName());
        }
        JwtClaimsSet claimsSet = parameters.getClaims();
        Map<String, Object> claims = new LinkedHashMap<>();
        claimsSet.getClaims().forEach((name, value) -> claims.put(name, jsonValue(value)));

        Map<String, Object> headers = new LinkedHashMap<>();
        headers.put("alg", ALGORITHM);
        headers.put("typ", TYPE);
        headers.put("kid", signingKeyId);

        String encodedHeaders;
        String encodedClaims;
        try {
            encodedHeaders = base64Url(jsonMapper.writeValueAsBytes(headers));
            encodedClaims = base64Url(jsonMapper.writeValueAsBytes(claims));
        } catch (JacksonException e) {
            throw new JwtEncodingException("cannot serialize jwt", e);
        }
        byte[] signingInput = (encodedHeaders + "." + encodedClaims).getBytes(StandardCharsets.US_ASCII);
        String tokenValue = encodedHeaders + "." + encodedClaims + "." + base64Url(crypto.signatures().sign(signingKeyId, signingInput));
        return new Jwt(tokenValue, claimsSet.getIssuedAt(), claimsSet.getExpiresAt(), headers, claims);
    }

    private static Object jsonValue(Object value) {
        if (value instanceof Instant instant) {
            return instant.getEpochSecond();
        }
        if (value instanceof Date date) {
            return date.toInstant().getEpochSecond();
        }
        return value;
    }

    private static String base64Url(byte[] value) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(value);
    }
}