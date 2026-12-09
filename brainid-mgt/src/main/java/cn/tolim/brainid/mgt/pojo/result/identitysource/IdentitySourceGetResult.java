package cn.tolim.brainid.mgt.pojo.result.identitysource;

import static cn.tolim.brainid.support.constant.BrainIdConstants.DEFAULT_DATE_TIME_FORMATTER_PATTERN;

import cn.tolim.brainid.communal.enums.identitysource.IdentitySourceProvider;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

@Data
@Schema(description = "Identity source details")
public class IdentitySourceGetResult implements Serializable {
  @Serial private static final long serialVersionUID = -1440230086940289961L;

  @Parameter(description = "ID")
  private String id;

  @Parameter(description = "Name")
  private String name;

  @Parameter(description = "Code")
  private String code;

  @DateTimeFormat(pattern = DEFAULT_DATE_TIME_FORMATTER_PATTERN)
  @Parameter(description = "Created time")
  private LocalDateTime createTime;

  @Parameter(description = "Platform")
  private IdentitySourceProvider provider;

  @Parameter(description = "Enabled")
  private Boolean enabled;

  @Parameter(description = "Configured")
  private Boolean configured;

  @Parameter(description = "Remark")
  private String remark;
}
