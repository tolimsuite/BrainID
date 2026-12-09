package cn.tolim.brainid.mgt.pojo.result.app;

import cn.tolim.brainid.communal.enums.app.AppProtocol;
import cn.tolim.brainid.communal.enums.app.AppType;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serializable;
import lombok.Data;

@Data
@Schema(description = "App list response")
public class AppListResult implements Serializable {

  @Parameter(description = "ID")
  private String id;

  @Parameter(description = "App name")
  private String name;

  @Parameter(description = "App type")
  private AppType type;

  @Parameter(description = "App icon")
  private String icon;

  @Parameter(description = "Template")
  private String template;

  @Parameter(description = "Protocol")
  private AppProtocol protocol;

  @Parameter(description = "Enabled")
  private Boolean enabled;

  @Parameter(description = "Remark")
  private String remark;
}
