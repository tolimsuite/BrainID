package cn.tolim.brainid.mgt.pojo.result.authn;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serializable;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
@Schema(description = "Identity source creation response")
public class IdentityProviderCreateResult implements Serializable {

  @Parameter(description = "ID")
  private String id;

  @Parameter(description = "Provider category")
  private String type;
}
