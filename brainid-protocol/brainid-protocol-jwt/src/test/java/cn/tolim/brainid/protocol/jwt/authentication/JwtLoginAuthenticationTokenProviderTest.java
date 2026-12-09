package cn.tolim.brainid.protocol.jwt.authentication;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import cn.tolim.brainid.protocol.jwt.JwtAuthorizationService;
import org.junit.jupiter.api.Test;

class JwtLoginAuthenticationTokenProviderTest {

  private final JwtLoginAuthenticationTokenProvider provider =
      new JwtLoginAuthenticationTokenProvider(mock(JwtAuthorizationService.class));

  @Test
  void supportsOnlyJwtLoginAuthenticationToken() {
    assertThat(provider.supports(JwtLoginAuthenticationToken.class)).isTrue();
    assertThat(provider.supports(JwtAuthenticationToken.class)).isFalse();
  }
}
