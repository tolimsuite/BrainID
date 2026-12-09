package cn.tolim.brainid.portal.pojo.result;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "Account binding")
public class BoundIdpListResult extends IdentityProviderResult {

  @Schema(description = "ID")
  private String id;

  @Schema(description = "IDP ID")
  private String idpId;

  @Schema(description = "Whether bound")
  private Boolean bound;
}
