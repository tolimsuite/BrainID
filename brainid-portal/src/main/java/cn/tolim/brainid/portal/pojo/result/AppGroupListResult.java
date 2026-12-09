package cn.tolim.brainid.portal.pojo.result;

import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serial;
import java.io.Serializable;
import lombok.Data;

@Data
@Schema(description = "Get grouped app list")
public class AppGroupListResult implements Serializable {

  @Serial private static final long serialVersionUID = 1263170640092199401L;

  @Schema(description = "App group ID")
  private String id;

  @Schema(description = "App group name")
  private String name;

  @Schema(description = "App count")
  private Integer appCount;
}
