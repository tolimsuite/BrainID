package cn.tolim.brainid.application.form.pojo;

import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serial;
import java.io.Serializable;
import lombok.Data;

@Data
@Schema(description = "Protocol endpoints")
public class AppFormProtocolEndpoint implements Serializable {

  @Serial private static final long serialVersionUID = -2261602995152894964L;

  @Schema(description = "IdP SSO endpoint")
  private String idpSsoEndpoint;
}
