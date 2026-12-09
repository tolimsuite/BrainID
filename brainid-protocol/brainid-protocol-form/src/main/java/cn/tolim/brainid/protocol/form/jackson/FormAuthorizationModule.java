package cn.tolim.brainid.protocol.form.jackson;

import cn.tolim.brainid.protocol.form.authentication.FormAuthenticationToken;
import tools.jackson.core.Version;
import tools.jackson.databind.JacksonModule;
import tools.jackson.databind.module.SimpleModule;

public class FormAuthorizationModule extends SimpleModule {

  public FormAuthorizationModule() {
    super(FormAuthorizationModule.class.getName(), new Version(1, 0, 0, null, null, null));
  }

  @Override
  public void setupModule(JacksonModule.SetupContext context) {
    context.setMixIn(FormAuthenticationToken.class, FormAuthenticationTokenMixin.class);
  }
}
