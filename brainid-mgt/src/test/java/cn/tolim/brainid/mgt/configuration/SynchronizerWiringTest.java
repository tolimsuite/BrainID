package cn.tolim.brainid.mgt.configuration;

import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.identitysource.core.event.IdentitySourceEventListener;
import cn.tolim.brainid.synchronizer.configuration.IdentitySourceBeanRegistry;
import cn.tolim.brainid.synchronizer.endpoint.IdentitySourceEventReceiveEndpoint;
import org.junit.jupiter.api.Test;

class SynchronizerWiringTest {

  @Test
  void synchronizerListenerAndEndpointAreOnManagementClasspath() {
    assertThat(IdentitySourceEventListener.class.isAssignableFrom(IdentitySourceBeanRegistry.class))
        .isTrue();
    assertThat(IdentitySourceEventReceiveEndpoint.class).isNotNull();
  }
}
