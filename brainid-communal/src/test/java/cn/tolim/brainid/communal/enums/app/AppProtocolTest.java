package cn.tolim.brainid.communal.enums.app;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class AppProtocolTest {

  @Test
  void resolvesProtocolCodeIgnoringCase() {
    assertThat(AppProtocol.getType("oidc")).isEqualTo(AppProtocol.OIDC);
    assertThat(AppProtocol.getType("OIDC")).isEqualTo(AppProtocol.OIDC);
  }
}
