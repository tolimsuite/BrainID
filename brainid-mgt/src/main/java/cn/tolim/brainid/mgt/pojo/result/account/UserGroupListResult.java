package cn.tolim.brainid.mgt.pojo.result.account;

import static cn.tolim.brainid.support.constant.BrainIdConstants.DEFAULT_DATE_TIME_FORMATTER_PATTERN;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;
import org.springframework.format.annotation.DateTimeFormat;

@Data
@Accessors(chain = true)
@Schema(description = "Query user group list")
public class UserGroupListResult implements Serializable {

  @Serial private static final long serialVersionUID = 3320953184046791392L;

  @Parameter(description = "User group ID")
  private String id;

  @Parameter(description = "User group name")
  private String name;

  @Parameter(description = "User group code")
  private String code;

  @Parameter(description = "Remark")
  private String remark;

  @DateTimeFormat(pattern = DEFAULT_DATE_TIME_FORMATTER_PATTERN)
  @Parameter(description = "Created time")
  private LocalDateTime createTime;
}
