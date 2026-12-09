package cn.tolim.brainid.mgt.pojo.query.identity;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serial;
import java.io.Serializable;
import lombok.Data;
import org.springdoc.core.annotations.ParameterObject;

@Data
@Schema(description = "Identity source list query")
@ParameterObject
public class IdentitySourceListQuery implements Serializable {
  @Serial private static final long serialVersionUID = -7110595216804896858L;

  @Parameter(description = "Identity source name")
  private String name;
}
