package cn.tolim.brainid.mgt.pojo.result.app;

import cn.tolim.brainid.communal.enums.app.AppProtocol;
import cn.tolim.brainid.communal.enums.app.AppType;
import cn.tolim.brainid.communal.enums.app.AuthorizationType;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import lombok.Data;

@Data
@Schema(description = "App response")
public class AppGetResult implements Serializable {

  @Schema(description = "ID")
  private String id;

  @Schema(description = "App name")
  private String name;

  @Schema(description = "App code")
  private String code;

  @Schema(description = "Client ID")
  private String clientId;

  @Schema(description = "Client secret")
  private String clientSecret;

  @Schema(description = "App type")
  private AppType type;

  @Schema(description = "App icon")
  private String icon;

  @Schema(description = "Template")
  private String template;

  @Schema(description = "Protocol")
  private AppProtocol protocol;

  @Schema(description = "Authorization type")
  private AuthorizationType authorizationType;

  @Schema(description = "Protocol name")
  private String protocolName;

  @Schema(description = "Enabled")
  private Boolean enabled;

  @Schema(description = "Created time")
  private LocalDateTime createTime;

  @Schema(description = "Remark")
  private String remark;

  @Parameter(description = "App group ID list")
  private List<String> groupIds;

  @Schema(description = "Open API scopes")
  private Set<String> openApiScopes;

  @Schema(description = "Open API allowed organization IDs")
  private Set<String> openApiOrganizationIds;
}
