package cn.tolim.brainid.openapi.pojo.query;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springdoc.core.annotations.ParameterObject;

@Data
@Schema(description = "App account query")
@ParameterObject
public class OapiV1AppAccountQuery {

  @Parameter(description = "appId")
  private String appId;

  @Parameter(description = "User ID")
  private String userId;

  @Parameter(description = "Username")
  private String username;

  @Parameter(description = "Account name")
  private String account;

  @Parameter(description = "Application name")
  private String appName;
}
