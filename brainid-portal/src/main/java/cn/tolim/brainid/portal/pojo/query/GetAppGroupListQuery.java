package cn.tolim.brainid.portal.pojo.query;

import cn.tolim.brainid.communal.enums.app.AppGroupType;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serializable;
import lombok.Data;
import org.springdoc.core.annotations.ParameterObject;

@Data
@Schema(description = "App group list query")
@ParameterObject
public class GetAppGroupListQuery implements Serializable {

  @Parameter(description = "Group name")
  private String name;

  @Parameter(description = "App name")
  private String appName;

  @Parameter(description = "Group code")
  private String code;

  @Parameter(description = "Group type")
  private AppGroupType type;
}
