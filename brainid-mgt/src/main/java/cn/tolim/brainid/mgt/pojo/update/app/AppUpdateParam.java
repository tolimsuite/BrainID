package cn.tolim.brainid.mgt.pojo.update.app;

import cn.tolim.brainid.communal.enums.app.AuthorizationType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.io.Serializable;
import java.util.List;
import java.util.Set;
import lombok.Data;

@Data
@Schema(description = "App update request")
public class AppUpdateParam implements Serializable {

  @Schema(description = "App ID")
  @NotNull(message = "{validation.mgt.id.required}")
  private String id;

  @Schema(description = "App name")
  private String name;

  @Schema(description = "App icon")
  private String icon;

  @Schema(description = "Authorization type")
  private AuthorizationType authorizationType;

  @Schema(description = "Remark")
  private String remark;

  @Schema(description = "App group ID")
  private List<String> groupIds;

  @Schema(description = "Open API scopes")
  private Set<String> openApiScopes;

  @Schema(description = "Open API allowed organization IDs")
  private Set<String> openApiOrganizationIds;
}
