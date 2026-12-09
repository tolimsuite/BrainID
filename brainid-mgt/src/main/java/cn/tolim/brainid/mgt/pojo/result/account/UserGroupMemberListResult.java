package cn.tolim.brainid.mgt.pojo.result.account;

import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serializable;
import lombok.Data;

@Data
@Schema(description = "User details response")
public class UserGroupMemberListResult implements Serializable {

  @Schema(description = "ID")
  private String id;

  @Schema(description = "Username")
  private String username;

  @Schema(description = "Full name")
  private String fullName;

  @Schema(description = "Email")
  private String email;

  @Schema(description = "Phone number")
  private String phone;

  @Schema(description = "Avatar URL")
  private String avatar;

  @Schema(description = "Organization display path")
  private String orgDisplayPath;
}
