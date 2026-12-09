package cn.tolim.brainid.application.oidc.pojo;

import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serial;
import java.io.Serializable;
import lombok.Data;

@Data
@Schema(description = "Protocol endpoints")
public class AppOidcProtocolEndpoint implements Serializable {

  @Serial private static final long serialVersionUID = -2261602995152894964L;

  @Schema(description = "Issuer")
  private String issuer;

  @Schema(description = "Discovery Endpoint")
  private String discoveryEndpoint;

  @Schema(description = "UserInfo Endpoint")
  private String userinfoEndpoint;

  @Schema(description = "Jwks Endpoint")
  private String jwksEndpoint;

  @Schema(description = "Revoke Endpoint")
  private String revokeEndpoint;

  @Schema(description = "Token Endpoint")
  private String tokenEndpoint;

  @Schema(description = "Authorization Endpoint")
  private String authorizationEndpoint;

  @Schema(description = "End Session Endpoint")
  private String endSessionEndpoint;
}
