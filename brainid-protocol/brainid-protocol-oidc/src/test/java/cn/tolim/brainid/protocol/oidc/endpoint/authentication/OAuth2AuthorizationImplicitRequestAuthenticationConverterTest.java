package cn.tolim.brainid.protocol.oidc.endpoint.authentication;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cn.tolim.brainid.protocol.oidc.authentication.OAuth2AuthorizationImplicitRequestAuthenticationException;
import cn.tolim.brainid.protocol.oidc.authentication.OAuth2AuthorizationImplicitRequestAuthenticationToken;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

class OAuth2AuthorizationImplicitRequestAuthenticationConverterTest {

  private final OAuth2AuthorizationImplicitRequestAuthenticationConverter converter =
      new OAuth2AuthorizationImplicitRequestAuthenticationConverter();

  @Test
  void convertsImplicitRequest() {
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/oauth2/authorize");
    request.addParameter("response_type", "id_token");
    request.addParameter("client_id", "client-id");
    request.addParameter("redirect_uri", "https://app.example.com/callback");
    request.addParameter("scope", "openid profile");
    request.addParameter("state", "state-value");

    OAuth2AuthorizationImplicitRequestAuthenticationToken token =
        (OAuth2AuthorizationImplicitRequestAuthenticationToken) converter.convert(request);

    assertThat(token.getClientId()).isEqualTo("client-id");
    assertThat(token.getRedirectUri()).isEqualTo("https://app.example.com/callback");
    assertThat(token.getScopes()).containsExactlyInAnyOrder("openid", "profile");
    assertThat(token.getResponseTypes()).containsExactly("id_token");
    assertThat(token.getState()).isEqualTo("state-value");
  }

  @Test
  void rejectsRequestWithoutResponseType() {
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/oauth2/authorize");
    request.addParameter("client_id", "client-id");
    request.addParameter("redirect_uri", "https://app.example.com/callback");

    assertThatThrownBy(() -> converter.convert(request))
        .isInstanceOf(OAuth2AuthorizationImplicitRequestAuthenticationException.class);
  }
}
