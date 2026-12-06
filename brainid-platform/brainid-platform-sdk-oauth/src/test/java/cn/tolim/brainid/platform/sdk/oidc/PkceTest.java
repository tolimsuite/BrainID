package cn.tolim.brainid.platform.sdk.oidc;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PkceTest {

    @Test
    void challengeMatchesRfc7636Example() {
        String verifier = "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk";

        assertThat(Pkce.codeChallengeS256(verifier))
                .isEqualTo("E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM");
    }

    @Test
    void generatedVerifierHasValidLength() {
        String verifier = Pkce.generateCodeVerifier();

        assertThat(verifier).hasSize(43);
        assertThat(verifier).matches("^[A-Za-z0-9\\-._~]{43,128}$");
        assertThat(Pkce.codeChallengeS256(verifier)).hasSize(43);
    }

    @Test
    void invalidVerifierIsRejected() {
        assertThatThrownBy(() -> Pkce.codeChallengeS256("short"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("codeVerifier");
    }
}
