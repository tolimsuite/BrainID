package cn.tolim.brainid.portal.pojo.query;

import cn.tolim.brainid.communal.enums.app.AppProtocol;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serial;
import java.io.Serializable;
import lombok.Data;
import org.springdoc.core.annotations.ParameterObject;

@Data
@Schema(description = "Query app list")
@ParameterObject
public class GetAppListQuery implements Serializable {

  @Serial private static final long serialVersionUID = -4981513177967939516L;

  @Parameter(description = "App name")
  private String name;

  @Parameter(description = "App group ID")
  private String groupId;

  @Parameter(description = "App protocol")
  private AppProtocol protocol;
}
