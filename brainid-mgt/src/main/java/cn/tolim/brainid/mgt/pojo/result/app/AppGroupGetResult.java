package cn.tolim.brainid.mgt.pojo.result.app;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@Schema(description = "Group response")
public class AppGroupGetResult implements Serializable {

  @Parameter(description = "ID")
  private String id;

  @Parameter(description = "Group name")
  private String name;

  @Parameter(description = "Group code")
  private String code;

  @Parameter(description = "Created time")
  private LocalDateTime createTime;

  @Parameter(description = "Remark")
  private String remark;
}
