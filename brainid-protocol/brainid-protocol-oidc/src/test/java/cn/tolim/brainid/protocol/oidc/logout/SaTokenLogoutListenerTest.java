package cn.tolim.brainid.protocol.oidc.logout;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import cn.tolim.brainid.protocol.oauth2.security.LoginSession;
import cn.tolim.brainid.protocol.oauth2.security.LoginSessionResolver;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.oauth2.server.authorization.oidc.authentication.OidcLogoutAuthenticationToken;

class SaTokenLogoutListenerTest {

    private final RecordingSessionResolver sessions = new RecordingSessionResolver();
    private final SaTokenLogoutListener listener = new SaTokenLogoutListener(
            request -> request.getHeader("X-Test-Token"), sessions);

    @Test
    void revokesTheSaTokenCarriedByTheRequest() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-Test-Token", "token-value");

        listener.onLogout(request, logoutToken());

        assertThat(sessions.loggedOutTokens).containsExactly("token-value");
    }

    @Test
    void doesNothingWithoutAToken() {
        listener.onLogout(new MockHttpServletRequest(), logoutToken());

        assertThat(sessions.loggedOutTokens).isEmpty();
    }

    private static OidcLogoutAuthenticationToken logoutToken() {
        return mock(OidcLogoutAuthenticationToken.class);
    }

    private static final class RecordingSessionResolver implements LoginSessionResolver {

        private final List<String> loggedOutTokens = new ArrayList<>();

        @Override
        public Optional<LoginSession> resolve(String tokenValue) {
            return Optional.empty();
        }

        @Override
        public void logout(String tokenValue) {
            loggedOutTokens.add(tokenValue);
        }
    }
}