package cn.tolim.brainid.openapi.authorization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.communal.entity.app.AppEntity;
import cn.tolim.brainid.communal.repository.app.AppRepository;
import cn.tolim.brainid.openapi.authorization.store.AccessTokenStore;
import cn.tolim.brainid.openapi.constant.OpenApiStatus;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class AuthorizationEndpointTest {

  private final AppRepository appRepository = mock(AppRepository.class);
  private final AccessTokenStore accessTokenStore = mock(AccessTokenStore.class);
  private final AuthorizationEndpoint endpoint =
      new AuthorizationEndpoint(appRepository, accessTokenStore);

  @Test
  void issuesAccessTokenForValidClient() {
    when(appRepository.findByClientId("client-id")).thenReturn(Optional.of(app()));
    GetAccessTokenRequest request = new GetAccessTokenRequest();
    request.setClientId("client-id");
    request.setClientSecret("client-secret");

    GetAccessTokenResponse response = endpoint.getAccessToken(request);

    assertThat(response.getCode()).isEqualTo(OpenApiStatus.SUCCESS.getCode());
    assertThat(response.getAccessToken()).isNotBlank();
    assertThat(response.getExpiresIn()).isPositive();
    verify(accessTokenStore).save(any(AccessToken.class));
  }

  @Test
  void rejectsInvalidClientSecret() {
    when(appRepository.findByClientId("client-id")).thenReturn(Optional.of(app()));
    GetAccessTokenRequest request = new GetAccessTokenRequest();
    request.setClientId("client-id");
    request.setClientSecret("wrong-secret");

    GetAccessTokenResponse response = endpoint.getAccessToken(request);

    assertThat(response.getCode()).isEqualTo(OpenApiStatus.INVALID_CLIENT_ID_OR_SECRET.getCode());
  }

  @Test
  void returnsRemainingLifetimeForExistingToken() {
    when(appRepository.findByClientId("client-id")).thenReturn(Optional.of(app()));
    when(accessTokenStore.findByClientId("client-id"))
        .thenReturn(new AccessToken("client-id", "existing-token", 7200));
    when(accessTokenStore.findRemainingExpiresIn("existing-token")).thenReturn(42L);
    GetAccessTokenRequest request = new GetAccessTokenRequest();
    request.setClientId("client-id");
    request.setClientSecret("client-secret");

    GetAccessTokenResponse response = endpoint.getAccessToken(request);

    assertThat(response.getCode()).isEqualTo(OpenApiStatus.SUCCESS.getCode());
    assertThat(response.getAccessToken()).isEqualTo("existing-token");
    assertThat(response.getExpiresIn()).isEqualTo(42);
    verify(accessTokenStore, never()).save(any(AccessToken.class));
  }

  @Test
  void issuesNewTokenWhenExistingTokenHasNoRemainingLifetime() {
    when(appRepository.findByClientId("client-id")).thenReturn(Optional.of(app()));
    when(accessTokenStore.findByClientId("client-id"))
        .thenReturn(new AccessToken("client-id", "expired-token", 7200));
    when(accessTokenStore.findRemainingExpiresIn("expired-token")).thenReturn(0L);
    GetAccessTokenRequest request = new GetAccessTokenRequest();
    request.setClientId("client-id");
    request.setClientSecret("client-secret");

    GetAccessTokenResponse response = endpoint.getAccessToken(request);

    assertThat(response.getAccessToken()).isNotBlank().isNotEqualTo("expired-token");
    assertThat(response.getExpiresIn()).isPositive();
    verify(accessTokenStore).save(any(AccessToken.class));
  }

  @Test
  void rejectsUnknownClient() {
    when(appRepository.findByClientId("unknown")).thenReturn(Optional.empty());
    GetAccessTokenRequest request = new GetAccessTokenRequest();
    request.setClientId("unknown");
    request.setClientSecret("client-secret");

    GetAccessTokenResponse response = endpoint.getAccessToken(request);

    assertThat(response.getCode()).isEqualTo(OpenApiStatus.INVALID_CLIENT_ID_OR_SECRET.getCode());
  }

  private AppEntity app() {
    AppEntity app = new AppEntity();
    app.setClientId("client-id");
    app.setClientSecret("client-secret");
    app.setEnabled(true);
    return app;
  }
}
