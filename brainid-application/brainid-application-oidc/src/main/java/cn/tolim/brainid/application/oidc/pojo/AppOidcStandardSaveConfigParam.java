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

  @NotNull(message = "{validation.application.oidc.grant_type.required}")
  @Schema(description = "Grant type")
  private List<@NotBlank(message = "{validation.application.oidc.grant_type.required}") String>
      authGrantTypes;

  @NotNull(message = "{validation.application.oidc.login_redirect_uri.required}")
  @Schema(description = "Login redirect URI")
  private List<
          @NotBlank(message = "{validation.application.oidc.login_redirect_uri.required}")
          @URL(message = "{validation.application.oidc.login_redirect_uri.invalid}") String>
      redirectUris;

  @Schema(description = "Post-logout redirect URI")
  private List<
          @NotBlank(message = "{validation.application.oidc.post_logout_redirect_uri.required}")
          @URL(message = "{validation.application.oidc.post_logout_redirect_uri.invalid}") String>
      postLogoutRedirectUris;

  @Schema(description = "Initiate login URL")
  private String initLoginUrl;

  @NotNull(message = "{validation.application.oidc.scope.required}")
  @Schema(description = "Scope")
  private List<String> grantScopes;

  @Schema(description = "Client authentication method")
  private List<String> clientAuthMethods;

  @Schema(description = "Require PKCE")
  private Boolean requireProofKey = false;

  @NotNull(message = "{validation.application.oidc.access_token_ttl.required}")
  @Schema(description = "Access token TTL")
  private Long accessTokenTimeToLive;

  @Schema(description = "Access token format")
  private String accessTokenFormat;

  @NotNull(message = "{validation.application.oidc.refresh_token_ttl.required}")
  @Schema(description = "Refresh token TTL")
  private Long refreshTokenTimeToLive;

  @NotNull(message = "{validation.application.oidc.authorization_code_ttl.required}")
  @Schema(description = "Authorization code TTL")
  private Long authorizationCodeTimeToLive;

  @Schema(description = "Device code TTL")
  private Long deviceCodeTimeToLive;

  @NotNull(message = "{validation.application.id_token_ttl.required}")
  @Schema(description = "ID token TTL")
  private Long idTokenTimeToLive;

  @NotBlank(message = "{validation.application.oidc.id_token_signing_algorithm.required}")
  @Schema(description = "ID token signing algorithm")
  private String idTokenSignatureAlgorithm;

  @Schema(description = "Token endpoint authentication signing algorithm")
  private String tokenEndpointAuthSigningAlgorithm;

  @Schema(description = "Reuse refresh token")
  private Boolean reuseRefreshToken;

  @Schema(description = "Require authorization consent")
  private Boolean requireAuthConsent;
}
