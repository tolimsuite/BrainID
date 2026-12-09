package cn.tolim.brainid.mgt.pojo.result.app;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
@Schema(description = "App creation response")
public class AppCreateResult implements Serializable {

  @Parameter(description = "ID")
  private String id;
}
