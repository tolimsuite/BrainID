package cn.tolim.brainid.mgt.pojo.query.account;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serial;
import java.io.Serializable;
import lombok.Data;
import org.springdoc.core.annotations.ParameterObject;

@Data
@Schema(description = "User group list query")
@ParameterObject
public class UserGroupListQuery implements Serializable {
  @Serial private static final long serialVersionUID = -7110595216804896858L;

  @Parameter(description = "User group name")
  private String name;

  @Parameter(description = "User group code")
  private String code;
}
