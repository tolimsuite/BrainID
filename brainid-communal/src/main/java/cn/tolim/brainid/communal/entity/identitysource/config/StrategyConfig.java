package cn.tolim.brainid.communal.entity.identitysource.config;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.io.Serial;
import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "Strategy configuration")
public class StrategyConfig implements Serializable {

  @Serial private static final long serialVersionUID = -1L;

  @Valid
  @NotNull(message = "Organization strategy is required")
  @Parameter(description = "Organization strategy")
  private Organization organization;

  @Valid
  @NotNull(message = "User strategy is required")
  @Parameter(description = "User strategy")
  private User user;

  @Data
  public static class Organization implements Serializable {

    @Serial private static final long serialVersionUID = -1L;

    @NotEmpty(message = "Target ID is required")
    @Parameter(description = "Target ID")
    private String targetId;
  }

  @Data
  public static class User implements Serializable {

    @Serial private static final long serialVersionUID = -1L;

    @Parameter(description = "Default password")
    private String defaultPassword;

    @Parameter(description = "Enabled")
    private Boolean enabled;

    @Parameter(description = "Email notification")
    private Boolean emailNotify;
  }
}
