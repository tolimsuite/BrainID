package cn.tolim.brainid.mgt.pojo.update.identity;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import java.io.Serial;
import java.io.Serializable;
import lombok.Data;

@Data
@Schema(description = "Identity source update request")
public class IdentitySourceUpdateParam implements Serializable {
  @Serial private static final long serialVersionUID = -1440230086940289961L;

  @Parameter(description = "ID")
  @NotEmpty(message = "{validation.mgt.id.required}")
  private String id;

  @Parameter(description = "Name")
  @NotEmpty(message = "{validation.mgt.name.required}")
  private String name;

  @Parameter(description = "Remark")
  private String remark;
}
