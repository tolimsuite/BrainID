package cn.tolim.brainid.portal.pojo.result;

import io.swagger.v3.oas.annotations.Parameter;
import java.io.Serial;
import java.io.Serializable;
import java.util.List;
import lombok.Builder;
import lombok.Data;

@Builder
@Data
public class LoginConfigResult implements Serializable {

  @Serial private static final long serialVersionUID = 7255002979319970337L;

  @Parameter(description = "IDPS")
  private List<IdentityProviderResult> idps;
}
