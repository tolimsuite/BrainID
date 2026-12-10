package cn.tolim.brainid.mgt.pojo.query.app;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serial;
import java.io.Serializable;
import lombok.Data;
import org.springdoc.core.annotations.ParameterObject;

@Data
@Schema(description = "App group app list query")
@ParameterObject
public class AppGroupAssociationListQuery implements Serializable {
  @Serial private static final long serialVersionUID = -7110595216804896858L;

  @Parameter(description = "App name")
  private String appName;
}
