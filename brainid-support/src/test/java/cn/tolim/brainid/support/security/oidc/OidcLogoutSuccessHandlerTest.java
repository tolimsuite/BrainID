package cn.tolim.brainid.support.security.oidc;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class OidcLogoutSuccessHandlerTest {

  private final OidcLogoutSuccessHandler handler =
      new OidcLogoutSuccessHandler(
          "mgt", "https://sso.example.com", "https://console.example.com/");

  @Test
  void buildsEndSessionUrlWithHintAndPostLogoutRedirect() {
    String url = handler.buildLogoutUrl("id-token");

    assertThat(url)
        .startsWith("https://sso.example.com/connect/logout?")
        .contains("id_token_hint=id-token")
        .contains("client_id=mgt")
        .contains("post_logout_redirect_uri=https://console.example.com/");
  }

  @Test
  void omitsThePostLogoutRedirectWhenItIsNotConfigured() {
    OidcLogoutSuccessHandler withoutRedirect =
        new OidcLogoutSuccessHandler("mgt", "https://sso.example.com", null);

    String url = withoutRedirect.buildLogoutUrl("id-token");

    assertThat(url).doesNotContain("post_logout_redirect_uri");
  }

  @Test
  void returnsNullWithoutAnIdTokenHint() {
    assertThat(handler.buildLogoutUrl(null)).isNull();
    assertThat(handler.buildLogoutUrl(" ")).isNull();
  }
}
