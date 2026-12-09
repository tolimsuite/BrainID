package cn.tolim.brainid.portal.pojo.result;

import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serial;
import java.io.Serializable;
import lombok.Data;

@Data
@Schema(description = "Third-party identity provider")
public class IdentityProviderResult implements Serializable {
  @Serial private static final long serialVersionUID = -6482651783349719888L;

  @Schema(description = "CODE")
  private String code;

  @Schema(description = "Name")
  private String name;

  @Schema(description = "Provider")
  private String type;

  @Schema(description = "Provider category")
  private String category;

  @Schema(description = "Authorization URI")
  private String authorizationUri;
}
