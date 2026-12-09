package cn.tolim.brainid.mgt.pojo.result.setting;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serializable;
import lombok.Data;
import lombok.RequiredArgsConstructor;

@Data
@RequiredArgsConstructor
@Schema(description = "Weak password list response")
public class WeakPasswordLibListResult implements Serializable {

  @Parameter(description = "value")
  private final String value;
}
