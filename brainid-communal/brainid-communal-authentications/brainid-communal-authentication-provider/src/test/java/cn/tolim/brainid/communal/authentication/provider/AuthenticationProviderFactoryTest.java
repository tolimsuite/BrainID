package cn.tolim.brainid.communal.authentication.provider;

import cn.tolim.brainid.communal.authentication.core.LoginCredential;
import cn.tolim.brainid.communal.authentication.core.realm.AbstractAuthenticationRealm;
import cn.tolim.brainid.communal.authentication.core.session.SessionManager;
import cn.tolim.brainid.communal.authentication.provider.AbstractAuthenticationProvider.AuthType;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AuthenticationProviderFactoryTest {

    @Test
    void dispatchesCredentialToProviderRegisteredForAuthType() {
        AuthenticationProviderFactory factory = new AuthenticationProviderFactory();
        factory.addAuthenticationProvider(new StubAuthenticationProvider(AuthType.NORMAL));

        Authentication result = factory.authenticate(
                new LoginCredential("alice", "secret", AuthType.NORMAL));

        assertThat(result.getPrincipal()).isEqualTo("normal-principal");
    }

    @Test
    void rejectsTrustedUnknownAndMissingPublicAuthTypes() {
        AuthenticationProviderFactory factory = new AuthenticationProviderFactory();
        factory.addAuthenticationProvider(new StubAuthenticationProvider(AuthType.NORMAL));
        factory.addAuthenticationProvider(new StubAuthenticationProvider(AuthType.TRUSTED));

        assertThatThrownBy(() -> factory.authenticate(
                new LoginCredential("admin", "", AuthType.TRUSTED)))
                .isInstanceOf(BadCredentialsException.class)
                .hasMessage("Authentication type is not allowed");
        assertThatThrownBy(() -> factory.authenticate(
                new LoginCredential("alice", "secret", "unknown")))
                .isInstanceOf(BadCredentialsException.class)
                .hasMessage("Authentication type is not allowed");
        assertThatThrownBy(() -> factory.authenticate(
                new LoginCredential("alice", "secret", null)))
                .isInstanceOf(BadCredentialsException.class)
                .hasMessage("Authentication type is not allowed");
    }

    @Test
    void trustedDispatchIsOnlyAvailableThroughInternalMethod() {
        AuthenticationProviderFactory factory = new AuthenticationProviderFactory();
        factory.addAuthenticationProvider(new StubAuthenticationProvider(AuthType.TRUSTED));

        Authentication result = factory.authenticateTrusted(
                new LoginCredential("admin", "", "cas"));

        assertThat(result.getPrincipal()).isEqualTo("trusted-principal");
    }

    @Test
    void rejectsProviderThatDoesNotReturnAuthentication() {
        AuthenticationProviderFactory factory = new AuthenticationProviderFactory();
        factory.addAuthenticationProvider(new NullAuthenticationProvider());

        assertThatThrownBy(() -> factory.authenticate(
                new LoginCredential("alice", "secret", AuthType.NORMAL)))
                .isInstanceOf(BadCredentialsException.class)
                .hasMessage("Authentication failed");
    }

    @Test
    void delegatesUserLookupsToInjectedRealm() {
        AbstractAuthenticationRealm realm = mock(AbstractAuthenticationRealm.class);
        SessionManager sessionManager = mock(SessionManager.class);
        UserInfo user = new UserInfo();
        user.setId("user-1");
        when(realm.loadUserInfo("alice", "")).thenReturn(user);
        when(realm.loadUserInfoById("user-1")).thenReturn(user);
        AuthenticationProviderFactory factory =
                new AuthenticationProviderFactory(realm, sessionManager);

        assertThat(factory.loadUserInfo("alice", "")).isSameAs(user);
        assertThat(factory.loadUserInfoById("user-1")).isSameAs(user);
    }

    private static final class StubAuthenticationProvider extends AbstractAuthenticationProvider {
        private final String authType;

        private StubAuthenticationProvider(String authType) {
            this.authType = authType;
        }

        @Override
        public String getProviderName() {
            return authType + PROVIDER_SUFFIX;
        }

        @Override
        public Authentication doAuthenticate(LoginCredential authentication) {
            return new UsernamePasswordAuthenticationToken(authType + "-principal", null);
        }
    }

    private static final class NullAuthenticationProvider extends AbstractAuthenticationProvider {

        @Override
        public String getProviderName() {
            return AuthType.NORMAL + PROVIDER_SUFFIX;
        }

        @Override
        public Authentication doAuthenticate(LoginCredential authentication) {
            return null;
        }
    }
}
