package cn.tolim.brainid.mgt.pojo.result.app;

import cn.tolim.brainid.communal.enums.app.AppProtocol;
import cn.tolim.brainid.communal.enums.app.AppType;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serializable;
import lombok.Data;

@Data
@Schema(description = "App template")
public class AppTemplateResult implements Serializable {

  @Parameter(description = "CODE")
  private String code;

  @Parameter(description = "Protocol")
  private AppProtocol protocol;

  @Parameter(description = "App type")
  private AppType type;

  @Parameter(description = "Name")
  private String name;

  @Parameter(description = "Icon")
  private String icon;

  @Parameter(description = "Description")
  private String desc;
}
