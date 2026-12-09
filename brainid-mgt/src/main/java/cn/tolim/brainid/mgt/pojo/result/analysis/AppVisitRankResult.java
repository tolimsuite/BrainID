package cn.tolim.brainid.mgt.pojo.result.analysis;

import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
@Schema(description = "App access frequency")
public class AppVisitRankResult implements Serializable {

  @Schema(description = "App name")
  private String name;

  @Schema(description = "Access count")
  private Long count;
}
