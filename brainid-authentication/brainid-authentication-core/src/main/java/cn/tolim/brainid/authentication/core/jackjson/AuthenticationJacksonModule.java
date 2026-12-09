package cn.tolim.brainid.authentication.core.jackjson;

import cn.tolim.brainid.authentication.core.IdentityProviderType;
import cn.tolim.brainid.authentication.core.authentication.IdentityProviderAuthentication;
import cn.tolim.brainid.authentication.core.authentication.IdentityProviderNotBindAuthentication;
import cn.tolim.brainid.authentication.core.authentication.IdentityProviderUserDetails;
import cn.tolim.brainid.authentication.core.authentication.OtpAuthentication;
import tools.jackson.core.Version;
import tools.jackson.databind.JacksonModule;

public class AuthenticationJacksonModule extends JacksonModule {

  @Override
  public String getModuleName() {
    return AuthenticationJacksonModule.class.getName();
  }

  @Override
  public Version version() {
    return new Version(1, 0, 0, null, null, null);
  }

  @Override
  public void setupModule(JacksonModule.SetupContext context) {

    context.setMixIn(
        IdentityProviderAuthentication.class, IdentityProviderAuthenticationTokenMixin.class);
    context.setMixIn(
        IdentityProviderNotBindAuthentication.class,
        IdentityProviderNotBindAuthenticationTokenMixin.class);
    context.setMixIn(OtpAuthentication.class, OtpAuthenticationTokenMixin.class);
    context.setMixIn(IdentityProviderUserDetails.class, IdentityProviderUserDetailsMixin.class);
    context.setMixIn(IdentityProviderType.class, IdentityProviderTypeMixin.class);
  }
}
