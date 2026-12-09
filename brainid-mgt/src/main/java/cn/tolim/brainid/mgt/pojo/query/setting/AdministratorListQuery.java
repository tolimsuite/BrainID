package cn.tolim.brainid.mgt.pojo.query.setting;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springdoc.core.annotations.ParameterObject;

@Data
@Schema(description = "Administrator list query")
@ParameterObject
public class AdministratorListQuery {

  @Parameter(description = "Username")
  private String username;

  @Parameter(description = "Phone number")
  private String phone;

  @Parameter(description = "Email address")
  private String email;
}
