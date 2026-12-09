package cn.tolim.brainid.protocol.oidc.jackson;

import java.util.List;
import org.springframework.security.oauth2.server.authorization.jackson.OAuth2AuthorizationServerJacksonModule;
import tools.jackson.databind.JacksonModule;

public class OidcProtocolJacksonModule {
  public OidcProtocolJacksonModule() {}

  public static List<JacksonModule> getModules() {
    return List.of(new OAuth2AuthorizationModule(), new OAuth2AuthorizationServerJacksonModule());
  }
}
