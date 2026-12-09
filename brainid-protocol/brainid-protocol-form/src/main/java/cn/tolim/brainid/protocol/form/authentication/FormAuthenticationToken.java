package cn.tolim.brainid.protocol.form.authentication;

import cn.tolim.brainid.application.form.model.FormProtocolConfig;
import java.util.ArrayList;
import lombok.Getter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.util.Assert;

public class FormAuthenticationToken extends AbstractAuthenticationToken {

  private final Authentication principal;

  @Getter private final String accountUsername;

  @Getter private final String accountCredential;

  @Getter private final FormProtocolConfig config;

  public FormAuthenticationToken(
      Authentication principal,
      String accountUsername,
      String accountCredential,
      FormProtocolConfig config) {
    super(new ArrayList<>());
    Assert.notNull(principal, "principal must not be null ");
    Assert.notNull(accountUsername, "accountUsername must not be null ");
    Assert.notNull(accountCredential, "accountCredential must not be null ");
    Assert.notNull(config, "config must not be null ");
    this.config = config;
    this.principal = principal;
    this.accountUsername = accountUsername;
    this.accountCredential = accountCredential;
    setAuthenticated(true);
  }

  @Override
  public Object getCredentials() {
    return "";
  }

  @Override
  public Object getPrincipal() {
    return this.principal;
  }
}
