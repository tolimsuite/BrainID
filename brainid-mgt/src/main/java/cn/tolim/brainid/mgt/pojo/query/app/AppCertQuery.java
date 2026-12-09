package cn.tolim.brainid.mgt.pojo.query.app;

import cn.tolim.brainid.communal.enums.app.AppCertUsingType;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import java.io.Serializable;
import lombok.Data;
import org.springdoc.core.annotations.ParameterObject;

@Data
@Schema(description = "App certificate list query")
@ParameterObject
public class AppCertQuery implements Serializable {

  @NotBlank(message = "App ID must not be empty")
  @Parameter(description = "App ID")
  private String appId;

  @Parameter(description = "Usage type")
  private AppCertUsingType usingType;
}
