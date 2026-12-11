package cn.tolim.brainid.mgt.pojo.save.identitysource;

import cn.tolim.brainid.communal.enums.identitysource.IdentitySourceProvider;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.io.Serial;
import java.io.Serializable;
import lombok.Data;

@Data
@Schema(description = "Identity source save request")
public class IdentitySourceCreateParam implements Serializable {

  @Serial private static final long serialVersionUID = 4217715726184249167L;

  @Parameter(description = "Name")
  @NotEmpty(message = "{validation.mgt.name.required}")
  private String name;

  @Parameter(description = "Identity source provider")
  @NotNull(message = "{validation.mgt.identity_source_provider.required}")
  private IdentitySourceProvider provider;

  @Parameter(description = "Remark")
  private String remark;
}
