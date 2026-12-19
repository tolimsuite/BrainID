package cn.tolim.brainid.openapi.authorization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.communal.entity.app.AppEntity;
import cn.tolim.brainid.communal.repository.app.AppRepository;
import cn.tolim.brainid.openapi.authorization.store.AccessTokenStore;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.Authentication;

class AccessTokenAuthenticationProviderTest {

  private final AccessTokenStore accessTokenStore = mock(AccessTokenStore.class);
  private final AppRepository appRepository = mock(AppRepository.class);
  private final AccessTokenAuthenticationProvider provider =
      new AccessTokenAuthenticationProvider(accessTokenStore, appRepository);

  @Test
  void authenticatesKnownAccessToken() {
    when(accessTokenStore.findByToken("token-value"))
        .thenReturn(new AccessToken("client-id", "token-value", 7200));
    when(appRepository.findByClientId("client-id")).thenReturn(Optional.of(app(true)));

    Authentication authentication =
        provider.authenticate(new AccessTokenAuthenticationToken("token-value"));

    assertThat(authentication.isAuthenticated()).isTrue();
    assertThat(authentication.getPrincipal()).isEqualTo("client-id");
  }

  @Test
  void rejectsTokenOfDisabledApplication() {
    when(accessTokenStore.findByToken("token-value"))
        .thenReturn(new AccessToken("client-id", "token-value", 7200));
    when(appRepository.findByClientId("client-id")).thenReturn(Optional.of(app(false)));

    assertThatThrownBy(() -> provider.authenticate(new AccessTokenAuthenticationToken("token-value")))
        .isInstanceOf(InvalidBearerTokenException.class);
  }

  @Test
  void rejectsTokenOfDeletedApplication() {
    when(accessTokenStore.findByToken("token-value"))
        .thenReturn(new AccessToken("client-id", "token-value", 7200));
    when(appRepository.findByClientId("client-id")).thenReturn(Optional.empty());

    assertThatThrownBy(() -> provider.authenticate(new AccessTokenAuthenticationToken("token-value")))
        .isInstanceOf(InvalidBearerTokenException.class);
  }

  @Test
  void rejectsUnknownAccessToken() {
    when(accessTokenStore.findByToken("unknown")).thenReturn(null);

    assertThatThrownBy(() -> provider.authenticate(new AccessTokenAuthenticationToken("unknown")))
        .isInstanceOf(InvalidBearerTokenException.class);
  }

  private AppEntity app(boolean enabled) {
    AppEntity app = new AppEntity();
    app.setClientId("client-id");
    app.setEnabled(enabled);
    return app;
  }
}
