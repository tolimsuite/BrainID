package cn.tolim.brainid.application.oidc.pojo;

import cn.tolim.brainid.communal.enums.app.AuthorizationType;
import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serial;
import java.io.Serializable;
import java.util.Set;
import lombok.Data;

@Data
@Schema(description = "OIDC configuration response")
public class AppOidcStandardConfigGetResult implements Serializable {

  @Serial private static final long serialVersionUID = 4177874005424703372L;

  @Schema(description = "SSO login URL")
  private String initLoginUrl;

  @Schema(description = "SSO authorization scope")
  private AuthorizationType authorizationType;

  @Schema(description = "Authorization grant types")
  private Set<String> authGrantTypes;

  @Schema(description = "Client authentication method")
  private Set<String> clientAuthMethods;

  @Schema(description = "Redirect URI")
  private Set<String> redirectUris;

  @Schema(description = "Post-logout redirect URI")
  private Set<String> postLogoutRedirectUris;

  @Schema(description = "Scopes")
  private Set<String> grantScopes;

  @Schema(description = "Enable PKCE")
  private Boolean requireProofKey;

  @Schema(description = "Token endpoint authentication signing algorithm")
  private String tokenEndpointAuthSigningAlgorithm;

  @Schema(description = "Require authorization consent")
  private Boolean requireAuthConsent;

  @Schema(description = "Access token TTL")
  private String accessTokenTimeToLive;

  @Schema(description = "Refresh token TTL")
  private String refreshTokenTimeToLive;

  @Schema(description = "Authorization code TTL (minutes)")
  private String authorizationCodeTimeToLive;

  @Schema(description = "Device code TTL (minutes)")
  private String deviceCodeTimeToLive;

  @Schema(description = "ID token TTL")
  private String idTokenTimeToLive;

  @Schema(description = "ID token signing algorithm")
  private String idTokenSignatureAlgorithm;

  @Schema(description = "Protocol endpoint domain")
  private AppOidcProtocolEndpoint protocolEndpoint;

  @Schema(description = "Access token format")
  private String accessTokenFormat;

  @Schema(description = "Reuse refresh token")
  private Boolean reuseRefreshToken;
}
