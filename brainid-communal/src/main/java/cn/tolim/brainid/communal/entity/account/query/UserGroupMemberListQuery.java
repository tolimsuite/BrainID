package cn.tolim.brainid.communal.entity.account.query;

import cn.tolim.brainid.support.i18n.Messages;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import java.io.Serial;
import java.io.Serializable;
import lombok.Data;
import org.springdoc.core.annotations.ParameterObject;

@Data
@Schema(description = "User group member list query")
@ParameterObject
public class UserGroupMemberListQuery implements Serializable {
  @Serial private static final long serialVersionUID = -7110595216804896858L;

  @NotEmpty(message = "{validation.communal.user_group.group_id.required}")
  @Parameter(description = "Group ID", hidden = true)
  private String id;

  @Parameter(description = "User name")
  private String fullName;
}
