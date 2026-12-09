package cn.tolim.brainid.protocol.form.authentication;

import cn.tolim.brainid.application.form.model.FormProtocolConfig;
import java.util.ArrayList;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.util.Assert;

public class FormRequestAuthenticationToken extends AbstractAuthenticationToken {
  private final Authentication principal;

  private final FormProtocolConfig config;

  public FormRequestAuthenticationToken(Authentication principal, FormProtocolConfig config) {
    super(new ArrayList<>());
    Assert.notNull(principal, "principal must not be null ");
    Assert.notNull(config, "config must not be null ");
    this.principal = principal;
    this.config = config;
  }

  @Override
  public Object getCredentials() {
    return "";
  }

  @Override
  public Object getPrincipal() {
    return this.principal;
  }

  public FormProtocolConfig getConfig() {
    return config;
  }
}
