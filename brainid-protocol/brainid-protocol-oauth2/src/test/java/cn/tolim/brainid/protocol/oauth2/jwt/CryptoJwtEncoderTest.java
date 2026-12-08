package cn.tolim.brainid.protocol.oauth2.jwt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.Map;

import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtEncodingException;
import tools.jackson.databind.json.JsonMapper;

class CryptoJwtEncoderTest {

    private static final String SIGNING_KEY_ID = "oauth2-test-signing";
    private static final CryptoFacade CRYPTO = CryptoFacade.create();
    private static final Instant ISSUED_AT = Instant.ofEpochSecond(1_700_000_000L);
    private static final Instant EXPIRES_AT = Instant.ofEpochSecond(1_700_000_300L);

    static {
        CRYPTO.signatures().ensureRsaKey(SIGNING_KEY_ID, 2048);
    }

    private final CryptoJwtEncoder encoder =
            new CryptoJwtEncoder(CRYPTO, SIGNING_KEY_ID, JsonMapper.builder().build());

    @AfterAll
    static void closeCrypto() {
        CRYPTO.close();
    }

    @Test
    void encodesACompactRs256JwsWithTheConfiguredKeyId() {
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("https://sso.example.com")
                .subject("42")
                .audience(List.of("reports-client"))
                .issuedAt(ISSUED_AT)
                .notBefore(ISSUED_AT)
                .expiresAt(EXPIRES_AT)
                .id("token-id")
                .claim("scope", List.of("openid", "profile"))
                .build();

        Jwt jwt = encoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(SignatureAlgorithm.RS256).build(), claims));

        String[] parts = jwt.getTokenValue().split("\\.");
        assertThat(parts).hasSize(3);
        Map<String, Object> header = decode(parts[0]);
        assertThat(header).containsEntry("alg", "RS256")
                .containsEntry("typ", "JWT")
                .containsEntry("kid", SIGNING_KEY_ID);
        assertThat(jwt.getHeaders()).containsEntry("alg", "RS256")
                .containsEntry("typ", "JWT")
                .containsEntry("kid", SIGNING_KEY_ID);

        Map<String, Object> payload = decode(parts[1]);
        assertThat(payload).containsEntry("iss", "https://sso.example.com")
                .containsEntry("sub", "42")
                .containsEntry("aud", List.of("reports-client"))
                .containsEntry("jti", "token-id")
                .containsEntry("scope", List.of("openid", "profile"));
        assertThat(epochSeconds(payload, "iat")).isEqualTo(ISSUED_AT.getEpochSecond());
        assertThat(epochSeconds(payload, "nbf")).isEqualTo(ISSUED_AT.getEpochSecond());
        assertThat(epochSeconds(payload, "exp")).isEqualTo(EXPIRES_AT.getEpochSecond());
        assertThat(jwt.getIssuedAt()).isEqualTo(ISSUED_AT);
        assertThat(jwt.getExpiresAt()).isEqualTo(EXPIRES_AT);
        assertThat(jwt.getClaims()).containsEntry("iat", ISSUED_AT.getEpochSecond())
                .containsEntry("exp", EXPIRES_AT.getEpochSecond());
    }

    @Test
    void signsWithTheCryptoFacadeKey() {
        Jwt jwt = encoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(SignatureAlgorithm.RS256).build(), claims()));

        String[] parts = jwt.getTokenValue().split("\\.");
        byte[] signingInput = (parts[0] + "." + parts[1]).getBytes(StandardCharsets.US_ASCII);
        byte[] signature = Base64.getUrlDecoder().decode(parts[2]);

        assertThat(CRYPTO.signatures().verify(SIGNING_KEY_ID, signingInput, signature)).isTrue();
    }

    @Test
    void encodesDateClaimsAsEpochSeconds() {
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject("42")
                .issuedAt(ISSUED_AT)
                .expiresAt(EXPIRES_AT)
                .claim("auth_time", Date.from(Instant.ofEpochSecond(1_700_000_100L)))
                .build();

        Jwt jwt = encoder.encode(JwtEncoderParameters.from(claims));

        Map<String, Object> payload = decode(jwt.getTokenValue().split("\\.")[1]);
        assertThat(epochSeconds(payload, "auth_time")).isEqualTo(1_700_000_100L);
    }

    @Test
    void defaultsToRs256WhenNoHeaderIsRequested() {
        Jwt jwt = encoder.encode(JwtEncoderParameters.from(claims()));

        assertThat(jwt.getHeaders()).containsEntry("alg", "RS256");
    }

    @Test
    void rejectsANonRs256Algorithm() {
        JwtEncoderParameters parameters = JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims());

        assertThatExceptionOfType(JwtEncodingException.class)
                .isThrownBy(() -> encoder.encode(parameters))
                .withMessage("only RS256 is supported but was HS256");
    }

    private static JwtClaimsSet claims() {
        return JwtClaimsSet.builder()
                .issuer("https://sso.example.com")
                .subject("42")
                .issuedAt(ISSUED_AT)
                .expiresAt(EXPIRES_AT)
                .build();
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> decode(String part) {
        try {
            return JsonMapper.builder().build()
                    .readValue(Base64.getUrlDecoder().decode(part), Map.class);
        } catch (Exception e) {
            throw new IllegalStateException("cannot decode test jwt part", e);
        }
    }

    private static long epochSeconds(Map<String, Object> claims, String name) {
        return ((Number) claims.get(name)).longValue();
    }
}