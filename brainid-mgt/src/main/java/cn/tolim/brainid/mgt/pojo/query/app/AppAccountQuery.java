package cn.tolim.brainid.mgt.pojo.query.app;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springdoc.core.annotations.ParameterObject;

@Data
@Schema(description = "App account query")
@ParameterObject
public class AppAccountQuery {

  @Parameter(description = "appId")
  private String appId;

  @Parameter(description = "User ID")
  private String userId;

  @Parameter(description = "Username")
  private String username;

  @Parameter(description = "Account name")
  private String account;

  @Parameter(description = "App name")
  private String appName;
}
