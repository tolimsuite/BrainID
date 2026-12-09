package cn.tolim.brainid.application.oidc.converter;

import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.application.oidc.pojo.AppOidcStandardSaveConfigParam;
import cn.tolim.brainid.communal.entity.app.AppOidcConfigEntity;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;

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
}
