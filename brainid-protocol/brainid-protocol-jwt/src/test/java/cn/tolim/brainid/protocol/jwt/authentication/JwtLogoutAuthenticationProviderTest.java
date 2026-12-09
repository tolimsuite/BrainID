package cn.tolim.brainid.protocol.jwt.authentication;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import cn.tolim.brainid.application.jwt.model.JwtProtocolConfig;
import cn.tolim.brainid.protocol.jwt.exception.JwtAuthenticationException;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.Authentication;

class JwtLogoutAuthenticationProviderTest {

  private final JwtLogoutAuthenticationProvider provider = new JwtLogoutAuthenticationProvider();

  @Test
  void acceptsMatchingPostLogoutRedirectUri() {
    JwtProtocolConfig config = config("https://app.example.com/logout");
    Authentication principal = mock(Authentication.class);
    JwtLogoutAuthenticationToken token =
        new JwtLogoutAuthenticationToken(
            principal, config, "https://app.example.com/logout", "session-id");

    Authentication result = provider.authenticate(token);

    assertThat(result).isSameAs(token);
  }

  @Test
  void rejectsMismatchedPostLogoutRedirectUri() {
    JwtProtocolConfig config = config("https://app.example.com/logout");
    JwtLogoutAuthenticationToken token =
        new JwtLogoutAuthenticationToken(
            mock(Authentication.class), config, "https://evil.example.com", "session-id");

    assertThatThrownBy(() -> provider.authenticate(token))
        .isInstanceOf(JwtAuthenticationException.class);
  }

  private JwtProtocolConfig config(String postLogoutRedirectUri) {
    return JwtProtocolConfig.builder()
        .appId("app-id")
        .appName("App")
        .clientId("client-id")
        .clientSecret("client-secret")
        .appCode("app-code")
        .appTemplate("jwt")
        .postLogoutRedirectUri(postLogoutRedirectUri)
        .build();
  }
}
