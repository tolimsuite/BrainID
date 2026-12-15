package cn.tolim.brainid.protocol.saml.endpoint;

import cn.tolim.brainid.application.core.context.ApplicationContext;
import cn.tolim.brainid.application.core.context.ApplicationContextHolder;
import cn.tolim.brainid.application.saml.model.SamlProtocolConfig;
import cn.tolim.brainid.support.i18n.Messages;
import java.util.Map;

final class SamlEndpointSupport {

  private SamlEndpointSupport() {}

  static SamlProtocolConfig currentConfig() {
    ApplicationContext context = ApplicationContextHolder.getApplicationContext();
    if (context == null) {
      throw new IllegalStateException(Messages.get("error.protocol.saml.context_unavailable"));
    }
    Map<String, Object> config = context.getConfig();
    Object value = config.get(SamlProtocolConfig.class.getName());
    if (value instanceof SamlProtocolConfig samlConfig) {
      return samlConfig;
    }
    throw new IllegalStateException(Messages.get("error.protocol.saml.context_unavailable"));
  }
}
