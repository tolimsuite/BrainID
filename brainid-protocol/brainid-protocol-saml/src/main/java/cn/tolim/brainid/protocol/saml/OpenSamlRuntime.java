package cn.tolim.brainid.protocol.saml;

import cn.tolim.brainid.support.i18n.Messages;
import se.swedenconnect.opensaml.OpenSAMLSecurityExtensionConfig;
import se.swedenconnect.opensaml.OpenSAMLInitializer;

public final class OpenSamlRuntime {

  private OpenSamlRuntime() {}

  public static void ensureInitialized() {
    try {
      OpenSAMLInitializer.getInstance().initialize(new OpenSAMLSecurityExtensionConfig());
    } catch (Exception e) {
      throw new IllegalStateException(
          Messages.get("error.protocol.saml.initialization_failed"), e);
    }
  }
}
