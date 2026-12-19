package cn.tolim.brainid.application.jwt.pojo;

import cn.tolim.brainid.communal.enums.app.JwtBindingType;
import cn.tolim.brainid.communal.enums.app.JwtIdTokenSubjectType;
import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serializable;
import lombok.Data;

@Data
@Schema(description = "JWT configuration response")
public class AppJwtConfigGetResult implements Serializable {

  @Schema(description = "Application ID")
  private String appId;

  @Schema(description = "SSO login URL")
  private String initLoginUrl;

  @Schema(description = "Redirect Url")
  private String redirectUrl;

  @Schema(description = "target link url")
  private String targetLinkUrl;

  @Schema(description = "SSO binding type")
  private JwtBindingType bindingType;

  private JwtIdTokenSubjectType idTokenSubjectType;

  @Schema(description = "Token TTL (seconds)")
  private String idTokenTimeToLive;

  @Schema(description = "Post logout redirect URI")
  private String postLogoutRedirectUri;

  @Schema(description = "Protocol endpoints")
  private AppJwtProtocolEndpoint protocolEndpoint;
}
