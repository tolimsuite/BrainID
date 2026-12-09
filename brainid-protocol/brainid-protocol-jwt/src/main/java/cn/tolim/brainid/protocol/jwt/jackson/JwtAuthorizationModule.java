package cn.tolim.brainid.protocol.jwt.jackson;

import cn.tolim.brainid.protocol.jwt.authentication.JwtAuthenticationToken;
import tools.jackson.core.Version;
import tools.jackson.databind.JacksonModule;
import tools.jackson.databind.module.SimpleModule;

public class JwtAuthorizationModule extends SimpleModule {

  public JwtAuthorizationModule() {
    super(JwtAuthorizationModule.class.getName(), new Version(1, 0, 0, null, null, null));
  }

  @Override
  public void setupModule(JacksonModule.SetupContext context) {
    context.setMixIn(JwtAuthenticationToken.class, JwtAuthenticationTokenMixin.class);
  }
}
