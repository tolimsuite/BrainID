package cn.tolim.brainid.mgt.pojo.result.analysis;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Top authentication methods response")
public class AuthnHotProviderResult {

  @Schema(description = "Authentication method")
  private String name;

  @Schema(description = "Usage count")
  private Long count;
}
