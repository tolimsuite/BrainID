package cn.tolim.brainid.mgt.pojo.save.identitysource;

import cn.tolim.brainid.communal.entity.identitysource.config.JobConfig;
import cn.tolim.brainid.communal.entity.identitysource.config.StrategyConfig;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.io.Serial;
import java.io.Serializable;
import java.util.Map;
import lombok.Data;

@Data
@Schema(description = "Save Identity source configuration request")
public class IdentitySourceConfigSaveParam implements Serializable {
  @Serial private static final long serialVersionUID = -1440230086940289961L;

  @Parameter(description = "ID")
  @NotEmpty(message = "{validation.mgt.id.required}")
  private String id;

  @NotNull(message = "{validation.mgt.provider_config.required}")
  @Parameter(description = "Provider configuration")
  private Map<String, Object> basicConfig;

  @NotNull(message = "{validation.mgt.strategy_config.required}")
  @Parameter(description = "Strategy configuration")
  private StrategyConfig strategyConfig;

  @Valid
  @NotNull(message = "{validation.mgt.job_config.required}")
  @Parameter(description = "Job configuration")
  private JobConfig jobConfig;
}
