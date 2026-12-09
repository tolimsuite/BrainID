package cn.tolim.brainid.application.jwt.model;

import cn.tolim.brainid.application.core.AbstractProtocolConfig;
import cn.tolim.brainid.communal.enums.app.JwtBindingType;
import cn.tolim.brainid.communal.enums.app.JwtIdTokenSubjectType;
import java.io.Serial;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.SuperBuilder;

@EqualsAndHashCode(callSuper = true)
@Data
@SuperBuilder
public class JwtProtocolConfig extends AbstractProtocolConfig {

  @Serial private static final long serialVersionUID = -3671812647788723766L;

  private String redirectUrl;

  private String targetLinkUrl;

  private JwtBindingType bindingType;

  private String idTokenTimeToLive;

  private String jwtPublicKey;

  private String jwtPrivateKey;

  private JwtIdTokenSubjectType idTokenSubjectType;

  private String postLogoutRedirectUri;

  private Boolean configured;
}
