package cn.tolim.brainid.protocol.oidc.endpoint.authentication;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cn.tolim.brainid.protocol.oidc.authentication.OAuth2AuthorizationResourceOwnerPasswordAuthenticationToken;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;

class OAuth2AuthorizationResourceOwnerPasswordAuthenticationConverterTest {

  private final OAuth2AuthorizationResourceOwnerPasswordAuthenticationConverter converter =
      new OAuth2AuthorizationResourceOwnerPasswordAuthenticationConverter();

  @AfterEach
  void clearContext() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void convertsPasswordGrantRequest() {
    SecurityContextHolder.getContext()
        .setAuthentication(new TestingAuthenticationToken("client", "credentials"));
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/oauth2/token");
    request.addParameter("grant_type", "password");
    request.addParameter("username", "alice");
    request.addParameter("password", "secret");
    request.addParameter("scope", "openid profile");

    Authentication authentication = converter.convert(request);

    assertThat(authentication)
        .isInstanceOf(OAuth2AuthorizationResourceOwnerPasswordAuthenticationToken.class);
    OAuth2AuthorizationResourceOwnerPasswordAuthenticationToken token =
        (OAuth2AuthorizationResourceOwnerPasswordAuthenticationToken) authentication;
    assertThat(token.getUsername()).isEqualTo("alice");
    assertThat(token.getPassword()).isEqualTo("secret");
    assertThat(token.getScopes()).containsExactlyInAnyOrder("openid", "profile");
  }

  @Test
  void rejectsRequestWithoutPassword() {
    SecurityContextHolder.getContext()
        .setAuthentication(new TestingAuthenticationToken("client", "credentials"));
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/oauth2/token");
    request.addParameter("grant_type", "password");
    request.addParameter("username", "alice");

    assertThatThrownBy(() -> converter.convert(request))
        .isInstanceOf(OAuth2AuthenticationException.class);
  }
}
