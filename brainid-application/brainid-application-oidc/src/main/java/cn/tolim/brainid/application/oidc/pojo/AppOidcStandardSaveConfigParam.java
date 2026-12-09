package cn.tolim.brainid.application.oidc.pojo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.io.Serial;
import java.io.Serializable;
import java.util.List;
import lombok.Data;
import org.hibernate.validator.constraints.URL;

@Data
@Schema(description = "OIDC application configuration parameters")
public class AppOidcStandardSaveConfigParam implements Serializable {

  @Serial private static final long serialVersionUID = 7257798528680745281L;

  @NotNull(message = "Grant type is required")
  @Schema(description = "Grant type")
  private List<@NotBlank(message = "Grant type is required") String> authGrantTypes;

  @NotNull(message = "Login redirect URI is required")
  @Schema(description = "Login redirect URI")
  private List<
          @NotBlank(message = "Login redirect URI is required")
          @URL(message = "Invalid login redirect URI") String>
      redirectUris;

  @Schema(description = "Post-logout redirect URI")
  private List<
          @NotBlank(message = "Post-logout redirect URI is required")
          @URL(message = "Invalid post-logout redirect URI") String>
      postLogoutRedirectUris;

  @Schema(description = "Initiate login URL")
  private String initLoginUrl;

  @NotNull(message = "Scope is required")
  @Schema(description = "Scope")
  private List<String> grantScopes;

  @Schema(description = "Client authentication method")
  private List<String> clientAuthMethods;

  @Schema(description = "Require PKCE")
  private Boolean requireProofKey = false;

  @NotNull(message = "Access token TTL is required")
  @Schema(description = "Access token TTL")
  private Long accessTokenTimeToLive;

  @Schema(description = "Access token format")
  private String accessTokenFormat;

  @NotNull(message = "Refresh token TTL is required")
  @Schema(description = "Refresh token TTL")
  private Long refreshTokenTimeToLive;

  @NotNull(message = "Authorization code TTL is required")
  @Schema(description = "Authorization code TTL")
  private Long authorizationCodeTimeToLive;

  @Schema(description = "Device code TTL")
  private Long deviceCodeTimeToLive;

  @NotNull(message = "ID token TTL is required")
  @Schema(description = "ID token TTL")
  private Long idTokenTimeToLive;

  @NotBlank(message = "ID token signing algorithm is required")
  @Schema(description = "ID token signing algorithm")
  private String idTokenSignatureAlgorithm;

  @Schema(description = "Token endpoint authentication signing algorithm")
  private String tokenEndpointAuthSigningAlgorithm;

  @Schema(description = "Reuse refresh token")
  private Boolean reuseRefreshToken;

  @Schema(description = "Require authorization consent")
  private Boolean requireAuthConsent;
}
