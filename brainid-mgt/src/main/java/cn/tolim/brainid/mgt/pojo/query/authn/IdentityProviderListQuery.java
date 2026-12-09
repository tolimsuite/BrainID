package cn.tolim.brainid.mgt.pojo.query.authn;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.io.Serial;
import java.io.Serializable;
import lombok.Data;
import org.springdoc.core.annotations.ParameterObject;

@Data
@Schema(description = "Identity provider list query")
@ParameterObject
public class IdentityProviderListQuery implements Serializable {

  @Serial private static final long serialVersionUID = 1191998425971892318L;

  @Parameter(description = "Identity provider name")
  private String name;

  @Parameter(description = "Identity provider category")
  @NotNull(message = "Identity provider category must not be empty")
  private String category;
}
