package cn.tolim.brainid.mgt.pojo.result.authn;

import cn.tolim.brainid.authentication.core.client.IdentityProviderConfig;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serial;
import java.io.Serializable;
import lombok.Data;

@Data
@Schema(description = "Get social identity providers")
public class IdentityProviderResult implements Serializable {
  @Serial private static final long serialVersionUID = -1440230086940289961L;

  @Parameter(description = "ID")
  private String id;

  @Parameter(description = "Name")
  private String name;

  @Parameter(description = "Provider category")
  private String type;

  @Parameter(description = "Configuration JSON")
  private IdentityProviderConfig config;

  @Parameter(description = "Displayed")
  private Boolean displayed;

  @Parameter(description = "Remark")
  private String remark;

  @Parameter(description = "Callback URL")
  private String redirectUri;
}
