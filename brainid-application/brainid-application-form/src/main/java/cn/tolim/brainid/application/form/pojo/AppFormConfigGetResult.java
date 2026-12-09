package cn.tolim.brainid.application.form.pojo;

import cn.tolim.brainid.communal.entity.app.AppFormConfigEntity;
import cn.tolim.brainid.communal.enums.app.FormEncryptType;
import cn.tolim.brainid.communal.enums.app.FormSubmitType;
import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serializable;
import java.util.List;
import lombok.Data;

@Data
@Schema(description = "Form configuration response")
public class AppFormConfigGetResult implements Serializable {

  @Schema(description = "Application ID")
  private String appId;

  @Schema(description = "SSO login URL")
  private String initLoginUrl;

  @Schema(description = "Login URL")
  private String loginUrl;

  @Schema(description = "Username field")
  private String usernameField;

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

  @Schema(description = "Submit type")
  private FormSubmitType submitType;

  @Schema(description = "Additional form fields")
  private List<AppFormConfigEntity.OtherField> otherField;

  @Schema(description = "Protocol endpoints")
  private AppFormProtocolEndpoint protocolEndpoint;
}
