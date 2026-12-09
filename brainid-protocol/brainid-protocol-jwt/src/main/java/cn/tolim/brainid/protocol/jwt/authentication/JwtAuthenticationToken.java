package cn.tolim.brainid.protocol.jwt.authentication;

import cn.tolim.brainid.application.jwt.model.JwtProtocolConfig;
import cn.tolim.brainid.protocol.jwt.token.IdToken;
import java.util.ArrayList;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.Authentication;

public class JwtAuthenticationToken extends AbstractAuthenticationToken {

  @Getter private final String id;

  private final Authentication principal;

  @Getter private final IdToken idToken;

  @Getter private final JwtProtocolConfig config;

  @Getter @Setter private String targetUrl;

  public JwtAuthenticationToken(
      Authentication principal, JwtProtocolConfig config, IdToken idToken) {
    super(new ArrayList<>());
    this.principal = principal;
    this.idToken = idToken;
    this.config = config;
    this.id = UUID.randomUUID().toString();
    setAuthenticated(true);
  }

  @Override
  public Object getCredentials() {
    return "";
  }

  @Override
  public Object getPrincipal() {
    return principal;
  }
}
