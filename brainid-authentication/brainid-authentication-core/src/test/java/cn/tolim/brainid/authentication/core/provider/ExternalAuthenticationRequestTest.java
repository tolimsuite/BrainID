package cn.tolim.brainid.authentication.core.provider;

import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;

class ExternalAuthenticationRequestTest {

    @Test
    void acceptsCodeAndRedirectUri() {
        new ExternalAuthenticationRequest("code-1", "https://sso.example.com/callback");
    }

    @Test
    void rejectsBlankCode() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new ExternalAuthenticationRequest(" ", "https://sso.example.com/callback"))
                .withMessage("code must not be blank");
    }

    @Test
    void rejectsBlankRedirectUri() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new ExternalAuthenticationRequest("code-1", " "))
                .withMessage("redirectUri must not be blank");
    }
}