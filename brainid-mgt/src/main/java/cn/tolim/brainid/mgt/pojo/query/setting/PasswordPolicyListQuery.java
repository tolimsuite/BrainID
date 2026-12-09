package cn.tolim.brainid.mgt.pojo.query.setting;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springdoc.core.annotations.ParameterObject;

@Data
@Schema(description = "Login policy list query")
@ParameterObject
public class PasswordPolicyListQuery {

  @Parameter(description = "Name")
  private String name;

  @Parameter(description = "Enabled")
  private Boolean enabled;
}
