package cn.tolim.brainid.portal.pojo.result;

import cn.tolim.brainid.communal.enums.app.AppProtocol;
import cn.tolim.brainid.communal.enums.app.AppType;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serial;
import java.io.Serializable;
import lombok.Data;

@Data
@Schema(description = "Get app list")
public class GetAppListResult implements Serializable {

  @Serial private static final long serialVersionUID = 1263170640092199401L;

  @Parameter(description = "ID")
  private String id;

  @Parameter(description = "CODE")
  private String code;

  @Parameter(description = "App type")
  private AppType type;

  @Parameter(description = "App protocol")
  private AppProtocol protocol;

  @Parameter(description = "App template")
  private String template;

  @Parameter(description = "App name")
  private String name;

  @Parameter(description = "ICON")
  private String icon;

  @Parameter(description = "SSO initiation URL")
  private String initLoginUrl;

  @Parameter(description = "App description")
  private String description;
}
