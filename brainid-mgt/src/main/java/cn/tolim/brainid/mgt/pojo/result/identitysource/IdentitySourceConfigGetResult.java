package cn.tolim.brainid.mgt.pojo.result.identitysource;

import cn.tolim.brainid.communal.entity.identitysource.config.JobConfig;
import cn.tolim.brainid.communal.entity.identitysource.config.StrategyConfig;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serial;
import java.io.Serializable;
import lombok.Data;

@Data
@Schema(description = "Get identity source configuration")
public class IdentitySourceConfigGetResult implements Serializable {
  @Serial private static final long serialVersionUID = -1440230086940289961L;

  @Parameter(description = "ID")
  private String id;

  @Parameter(description = "Configured")
  private Boolean configured;

  @Parameter(description = "Basic configuration")
  private Object basicConfig;

  @Parameter(description = "Strategy configuration")
  private StrategyConfig strategyConfig;

  @Parameter(description = "Job configuration")
  private JobConfig jobConfig;
}
