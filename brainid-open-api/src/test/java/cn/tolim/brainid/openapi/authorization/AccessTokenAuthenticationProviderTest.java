package cn.tolim.brainid.openapi.authorization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.openapi.authorization.store.AccessTokenStore;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.Authentication;

class AccessTokenAuthenticationProviderTest {

  private final AccessTokenStore accessTokenStore = mock(AccessTokenStore.class);
  private final AccessTokenAuthenticationProvider provider =
      new AccessTokenAuthenticationProvider(accessTokenStore);

  @Test
  void authenticatesKnownAccessToken() {
    when(accessTokenStore.findByToken("token-value"))
        .thenReturn(new AccessToken("client-id", "token-value", 7200));

    Authentication authentication =
        provider.authenticate(new AccessTokenAuthenticationToken("token-value"));

    assertThat(authentication.isAuthenticated()).isTrue();
    assertThat(authentication.getPrincipal()).isEqualTo("client-id");
  }

  @Test
  void rejectsUnknownAccessToken() {
    when(accessTokenStore.findByToken("unknown")).thenReturn(null);

    assertThatThrownBy(() -> provider.authenticate(new AccessTokenAuthenticationToken("unknown")))
        .isInstanceOf(InvalidBearerTokenException.class);
  }
}
