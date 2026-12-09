package cn.tolim.brainid.mgt.pojo.query.app;

import cn.tolim.brainid.communal.enums.app.AppPolicySubjectType;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springdoc.core.annotations.ParameterObject;

@Data
@Schema(description = "App access policy query parameters")
@ParameterObject
public class AppAccessPolicyQuery {

  @Parameter(description = "App ID")
  private String appId;

  @Parameter(description = "Subject name")
  private String subjectName;

  @Parameter(description = "Subject ID")
  private String subjectId;

  @Parameter(description = "Subject type")
  private AppPolicySubjectType subjectType;

  @Parameter(description = "App name")
  private String appName;
}
