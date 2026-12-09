package cn.tolim.brainid.mgt.pojo.query.app;

import cn.tolim.brainid.communal.enums.app.AppGroupType;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serializable;
import lombok.Data;
import org.springdoc.core.annotations.ParameterObject;

@Data
@Schema(description = "App group list query")
@ParameterObject
public class AppGroupListQuery implements Serializable {

  @Parameter(description = "Group name")
  private String name;

  @Parameter(description = "App name")
  private String appName;

  @Parameter(description = "Group code")
  private String code;

  @Parameter(description = "Group type")
  private AppGroupType type;
}
