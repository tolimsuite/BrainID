package cn.tolim.brainid.application.form.pojo;

import cn.tolim.brainid.communal.entity.app.AppFormConfigEntity;
import cn.tolim.brainid.communal.enums.app.FormEncryptType;
import cn.tolim.brainid.communal.enums.app.FormSubmitType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.io.Serial;
import java.io.Serializable;
import java.util.List;
import lombok.Data;

@Data
@Schema(description = "Form application configuration parameters")
public class AppFormSaveConfigParam implements Serializable {

  @Serial private static final long serialVersionUID = 7257798528680745281L;

  @Schema(description = "Initiate login URL")
  private String initLoginUrl;

  @NotBlank(message = "Login URL is required")
  @Schema(description = "Login URL")
  private String loginUrl;

  @NotBlank(message = "Username field is required")
  @Schema(description = "Username field")
  private String usernameField;

  @NotBlank(message = "Password field is required")
  @Schema(description = "Password field")
  private String passwordField;

  @Schema(name = "Password encryption type")
  private FormEncryptType passwordEncryptType;

  @Schema(name = "Password encryption key")
  private String passwordEncryptKey;

  @Schema(name = "Username encryption type")
  private FormEncryptType usernameEncryptType;

  @Schema(name = "Username encryption key")
  private String usernameEncryptKey;

  @NotNull(message = "Submit type is required")
  @Schema(description = "Submit type")
  private FormSubmitType submitType;

  @Schema(description = "Additional form fields")
  private List<AppFormConfigEntity.OtherField> otherField;
}
