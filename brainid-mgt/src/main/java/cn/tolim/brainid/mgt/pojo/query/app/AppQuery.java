package cn.tolim.brainid.mgt.pojo.query.app;

import cn.tolim.brainid.communal.enums.app.AppProtocol;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serializable;
import lombok.Data;
import org.springdoc.core.annotations.ParameterObject;

@Data
@Schema(description = "App list query")
@ParameterObject
public class AppQuery implements Serializable {

  @Parameter(description = "App name")
  private String name;

  @Parameter(description = "Protocol type")
  private AppProtocol protocol;
}
