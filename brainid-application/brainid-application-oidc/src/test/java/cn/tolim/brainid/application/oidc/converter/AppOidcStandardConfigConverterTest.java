package cn.tolim.brainid.application.oidc.converter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mockStatic;

import cn.tolim.brainid.application.oidc.pojo.AppOidcStandardSaveConfigParam;
import cn.tolim.brainid.communal.entity.app.AppOidcConfigEntity;
import cn.tolim.brainid.communal.entity.app.po.AppOidcConfigPO;
import cn.tolim.brainid.communal.enums.app.AuthorizationType;
import cn.tolim.brainid.core.context.ContextService;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

class AppOidcStandardConfigConverterTest {

  @Test
  void mapsSaveParamToEntity() {
    AppOidcStandardSaveConfigParam param = new AppOidcStandardSaveConfigParam();
    param.setClientAuthMethods(List.of("client_secret_basic"));
    param.setAuthGrantTypes(List.of("authorization_code", "refresh_token"));
    param.setRedirectUris(List.of("https://app.example.com/callback"));
    param.setPostLogoutRedirectUris(List.of("https://app.example.com/logout"));
    param.setGrantScopes(List.of("openid", "profile"));
    param.setRequireAuthConsent(true);
    param.setRequireProofKey(true);
    param.setTokenEndpointAuthSigningAlgorithm("RS256");
    param.setRefreshTokenTimeToLive(30L);
    param.setAuthorizationCodeTimeToLive(5L);
    param.setDeviceCodeTimeToLive(5L);
    param.setIdTokenTimeToLive(30L);
    param.setAccessTokenTimeToLive(20L);
    param.setIdTokenSignatureAlgorithm("RS256");
    param.setAccessTokenFormat("reference");
    param.setReuseRefreshToken(false);

    AppOidcConfigEntity entity =
        new AppOidcStandardConfigConverter().appOidcStandardSaveConfigParamToEntity(param);

    assertThat(entity.getClientAuthMethods()).containsExactly("client_secret_basic");
    assertThat(entity.getAuthGrantTypes()).containsExactly("authorization_code", "refresh_token");
    assertThat(entity.getRedirectUris()).containsExactly("https://app.example.com/callback");
    assertThat(entity.getPostLogoutRedirectUris())
        .containsExactly("https://app.example.com/logout");
    assertThat(entity.getGrantScopes()).containsExactly("openid", "profile");
    assertThat(entity.getRequireAuthConsent()).isTrue();
    assertThat(entity.getRequireProofKey()).isTrue();
    assertThat(entity.getTokenEndpointAuthSigningAlgorithm()).isEqualTo("RS256");
    assertThat(entity.getRefreshTokenTimeToLive()).isEqualTo(Duration.ofMinutes(30));
    assertThat(entity.getAuthorizationCodeTimeToLive()).isEqualTo(Duration.ofMinutes(5));
    assertThat(entity.getDeviceCodeTimeToLive()).isEqualTo(Duration.ofMinutes(5));
    assertThat(entity.getIdTokenTimeToLive()).isEqualTo(Duration.ofMinutes(30));
    assertThat(entity.getAccessTokenTimeToLive()).isEqualTo(Duration.ofMinutes(20));
    assertThat(entity.getIdTokenSignatureAlgorithm()).isEqualTo("RS256");
    assertThat(entity.getAccessTokenFormat()).isEqualTo("reference");
    assertThat(entity.getReuseRefreshToken()).isFalse();
  }

  @Test
  void returnsClientAuthConsentAndSigningAlgorithmFromTheStoredConfig() {
    AppOidcConfigEntity entity = new AppOidcConfigEntity();
    entity.setAppId("app-id");
    entity.setClientAuthMethods(Set.of("client_secret_basic"));
    entity.setRequireAuthConsent(true);
    entity.setRequireProofKey(true);
    entity.setTokenEndpointAuthSigningAlgorithm("RS256");
    entity.setRefreshTokenTimeToLive(Duration.ofMinutes(30));
    entity.setAuthorizationCodeTimeToLive(Duration.ofMinutes(5));
    entity.setDeviceCodeTimeToLive(Duration.ofMinutes(5));
    entity.setIdTokenTimeToLive(Duration.ofMinutes(30));
    entity.setAccessTokenTimeToLive(Duration.ofMinutes(20));
    entity.setIdTokenSignatureAlgorithm("RS256");
    entity.setAccessTokenFormat("reference");
    entity.setReuseRefreshToken(false);
    AppOidcConfigPO config =
        new AppOidcConfigPO(
            entity,
            "app-code",
            "app-name",
            "oidc",
            "client-id",
            "client-secret",
            "https://app.example.com/login",
            AuthorizationType.AUTHORIZATION,
            true,
            true);

    try (MockedStatic<ContextService> contextService = mockStatic(ContextService.class)) {
      contextService
          .when(ContextService::getOidcPublicBaseUrl)
          .thenReturn("https://auth.example.com");

      var result =
          new AppOidcStandardConfigConverter().entityConverterToOidcConfigResult(config);

      assertThat(result.getClientAuthMethods()).containsExactly("client_secret_basic");
      assertThat(result.getTokenEndpointAuthSigningAlgorithm()).isEqualTo("RS256");
      assertThat(result.getRequireAuthConsent()).isTrue();
    }
  }
}
