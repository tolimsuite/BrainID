package cn.tolim.brainid.application.jwt.pojo;

import cn.tolim.brainid.communal.enums.app.JwtBindingType;
import cn.tolim.brainid.communal.enums.app.JwtIdTokenSubjectType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.io.Serial;
import java.io.Serializable;
import lombok.Data;

@Data
@Schema(description = "JWT application configuration parameters")
public class AppJwtSaveConfigParam implements Serializable {

  @Serial private static final long serialVersionUID = 7257798528680745281L;

  @Schema(description = "Initiate login URL")
  private String initLoginUrl;

  @NotBlank(message = "{validation.application.jwt.redirect_uri.required}")
  @Schema(description = "Redirect Url")
  private String redirectUrl;

  @Schema(description = "target link url")
  private String targetLinkUrl;

  @NotNull(message = "{validation.application.jwt.id_token_subject_type.required}")
  private JwtIdTokenSubjectType idTokenSubjectType;

  @NotNull(message = "{validation.application.id_token_ttl.required}")
  @Max(value = 84600)
  @Min(value = 1)
  @Schema(description = "ID token TTL")
  private Integer idTokenTimeToLive;

  @NotNull(message = "{validation.application.jwt.binding_type.required}")
  private JwtBindingType bindingType;

  @Schema(description = "Post logout redirect URI")
  private String postLogoutRedirectUri;
}
