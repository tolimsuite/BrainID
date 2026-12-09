package cn.tolim.brainid.audit.repository.result;

import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Login region response")
public class AuthnZoneResult implements Serializable {

  @Schema(description = "Province code")
  private String name;

  @Schema(description = "Login count")
  private Long count;
}
