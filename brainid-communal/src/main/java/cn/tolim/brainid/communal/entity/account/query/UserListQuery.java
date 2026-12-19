package cn.tolim.brainid.communal.entity.account.query;

import cn.tolim.brainid.communal.enums.UserStatus;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serial;
import java.io.Serializable;
import java.util.Set;
import lombok.Data;
import org.springdoc.core.annotations.ParameterObject;

@Data
@Schema(description = "User list query")
@ParameterObject
public class UserListQuery implements Serializable {
  @Serial private static final long serialVersionUID = -7110595216804896858L;

  @Parameter(description = "Username")
  private String username;

  @Parameter(description = "Full name")
  private String fullName;

  @Parameter(description = "Username, full name, email or phone keyword")
  private String keyword;

  @Parameter(description = "Email")
  private String email;

  @Parameter(description = "Phone number")
  private String phone;

  @Parameter(description = "Organization ID")
  private String organizationId;

  @Parameter(description = "Include child organizations")
  private Boolean inclSubOrganization;

  @Parameter(description = "Status")
  private UserStatus status;

  @Parameter(description = "Data origin")
  private String dataOrigin;

  @Parameter(description = "Include administrator accounts")
  private Boolean includeAdministrator;

  @Schema(hidden = true)
  @Parameter(hidden = true)
  private Set<String> allowedOrganizationIds;
}
