package cn.tolim.brainid.audit.endpoint.pojo;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.Set;
import lombok.Data;
import org.springdoc.core.annotations.ParameterObject;

@Data
@Schema(description = "Dictionary response")
@ParameterObject
public class DictResult {

  @Parameter(description = "Group name")
  private String name;

  @Parameter(description = "Group code")
  private String code;

  @Parameter(description = "Type")
  private Set<AuditType> types;

  @Data
  @Schema(description = "Audit type")
  public static class AuditType {

    @Parameter(description = "Name")
    private String name;

    @Parameter(description = "CODE")
    private String code;
  }
}
