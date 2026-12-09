package cn.tolim.brainid.audit.repository.result;

import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Authentication quantity response")
public class AuthnQuantityResult implements Serializable {

  @Schema(description = "Name")
  private String name;

  @Schema(description = "Count")
  private Long count;

  @Schema(description = "Status")
  private String status;
}
