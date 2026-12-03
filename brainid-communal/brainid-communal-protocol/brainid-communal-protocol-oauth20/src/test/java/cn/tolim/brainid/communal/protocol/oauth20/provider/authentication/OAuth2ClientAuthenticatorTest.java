package cn.tolim.brainid.communal.protocol.oauth20.provider.authentication;

import cn.tolim.brainid.communal.core.http.AuthorizationHeaderUtils;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OAuth2ClientAuthenticatorTest {

    @Test
    void authenticatedBasicClientReturnsClientId() {
        OAuth2ClientAuthenticator authenticator = authenticator((authentication) -> {
            if (!"secret".equals(authentication.getCredentials())) {
                throw new BadCredentialsException("bad credentials");
            }
            return new UsernamePasswordAuthenticationToken(
                    authentication.getPrincipal(), authentication.getCredentials(), List.of());
        });
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization",
                AuthorizationHeaderUtils.createBasic("client-1", "secret"));

        assertThat(authenticator.authenticate(request)).isEqualTo("client-1");
    }

    @Test
    void missingBasicAuthenticationIsRejected() {
        OAuth2ClientAuthenticator authenticator = authenticator((authentication) -> {
            throw new AssertionError("authentication must not run");
        });

        assertThatThrownBy(() -> authenticator.authenticate(new MockHttpServletRequest()))
                .isInstanceOf(InsufficientAuthenticationException.class);
    }

    @Test
    void invalidClientSecretIsRejected() {
        OAuth2ClientAuthenticator authenticator = authenticator((authentication) -> {
            throw new BadCredentialsException("bad credentials");
        });
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization",
                AuthorizationHeaderUtils.createBasic("client-1", "wrong"));

        assertThatThrownBy(() -> authenticator.authenticate(request))
                .isInstanceOf(InsufficientAuthenticationException.class);
    }

    private OAuth2ClientAuthenticator authenticator(AuthenticationManager manager) {
        return new OAuth2ClientAuthenticator(manager);
    }
}
