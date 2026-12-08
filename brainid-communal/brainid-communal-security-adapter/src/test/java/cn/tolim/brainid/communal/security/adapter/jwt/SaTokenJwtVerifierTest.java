package cn.tolim.brainid.communal.security.adapter.jwt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.util.Map;

import cn.dev33.satoken.jwt.SaJwtUtil;
import cn.tolim.brainid.communal.core.error.UnauthorizedException;
import cn.tolim.brainid.communal.security.adapter.token.JwtTokenVerifier;
import org.junit.jupiter.api.Test;

class SaTokenJwtVerifierTest {

    private static final String LOGIN_TYPE = "login";
    private static final String OTHER_LOGIN_TYPE = "resource-server";
    private static final String SECRET_KEY = "synthetic-jwt-adapter-hs256-secret";
    private static final String OTHER_SECRET_KEY = "synthetic-jwt-adapter-other-secret";
    private static final String LOGIN_ID = "synthetic-subject-0001";
    private static final String DEVICE_TYPE = "web";
    private static final long VALID_TIMEOUT_SECONDS = 3600;
    // A negative timeout places the expiry claim in the past without waiting on the clock.
    private static final long EXPIRED_TIMEOUT_SECONDS = -2;

    private final JwtTokenVerifier verifier =
            new SaTokenJwtVerifier(new JwtAdapterProperties(SECRET_KEY, LOGIN_TYPE));

    @Test
    void returnsLoginIdForValidToken() {
        String token = token(LOGIN_TYPE, LOGIN_ID, VALID_TIMEOUT_SECONDS, SECRET_KEY);

        assertThat(verifier.verify(token)).contains(LOGIN_ID);
    }

    @Test
    void returnsEmptyForTokenSignedWithAnotherSecret() {
        String token = token(LOGIN_TYPE, LOGIN_ID, VALID_TIMEOUT_SECONDS, OTHER_SECRET_KEY);

        assertThat(verifier.verify(token)).isEmpty();
    }

    @Test
    void returnsEmptyForTamperedToken() {
        String tampered = tamperSignature(token(LOGIN_TYPE, LOGIN_ID, VALID_TIMEOUT_SECONDS, SECRET_KEY));

        assertThat(verifier.verify(tampered)).isEmpty();
    }

    @Test
    void returnsEmptyForExpiredToken() {
        String token = token(LOGIN_TYPE, LOGIN_ID, EXPIRED_TIMEOUT_SECONDS, SECRET_KEY);

        assertThat(verifier.verify(token)).isEmpty();
    }

    @Test
    void returnsEmptyForTokenOfAnotherLoginType() {
        String token = token(OTHER_LOGIN_TYPE, LOGIN_ID, VALID_TIMEOUT_SECONDS, SECRET_KEY);

        assertThat(verifier.verify(token)).isEmpty();
    }

    @Test
    void returnsEmptyForTokenWithoutLoginId() {
        String token = SaJwtUtil.createToken(
                Map.of(
                        SaJwtUtil.LOGIN_TYPE, LOGIN_TYPE,
                        SaJwtUtil.EFF, System.currentTimeMillis() + 60_000L),
                SECRET_KEY);
        assertThat(SaJwtUtil.getTimeout(token, LOGIN_TYPE, SECRET_KEY)).isPositive();

        assertThat(verifier.verify(token)).isEmpty();
    }

    @Test
    void returnsEmptyForMalformedToken() {
        assertThat(verifier.verify("not-a-jwt")).isEmpty();
    }

    @Test
    void returnsEmptyForMissingToken() {
        assertThat(verifier.verify(null)).isEmpty();
        assertThat(verifier.verify("")).isEmpty();
        assertThat(verifier.verify("   ")).isEmpty();
    }

    @Test
    void requireReturnsLoginIdForValidToken() {
        String token = token(LOGIN_TYPE, LOGIN_ID, VALID_TIMEOUT_SECONDS, SECRET_KEY);

        assertThat(verifier.require(token)).isEqualTo(LOGIN_ID);
    }

    @Test
    void requireRejectsTamperedToken() {
        String tampered = tamperSignature(token(LOGIN_TYPE, LOGIN_ID, VALID_TIMEOUT_SECONDS, SECRET_KEY));

        assertThatExceptionOfType(UnauthorizedException.class)
                .isThrownBy(() -> verifier.require(tampered))
                .withMessage("invalid token")
                .satisfies(failure -> assertThat(failure.getCode()).isEqualTo("INVALID_TOKEN"));
    }

    @Test
    void requireRejectsMissingToken() {
        assertThatExceptionOfType(UnauthorizedException.class)
                .isThrownBy(() -> verifier.require(null))
                .withMessage("invalid token")
                .satisfies(failure -> assertThat(failure.getCode()).isEqualTo("INVALID_TOKEN"));
    }

    private static String token(String loginType, String loginId, long timeoutSeconds, String secretKey) {
        return SaJwtUtil.createToken(loginType, loginId, DEVICE_TYPE, timeoutSeconds, Map.of(), secretKey);
    }

    private static String tamperSignature(String token) {
        char last = token.charAt(token.length() - 1);
        char replacement = last == 'A' ? 'B' : 'A';
        return token.substring(0, token.length() - 1) + replacement;
    }
}