package cn.tolim.brainid.openapi.pojo.update;

import cn.tolim.brainid.communal.enums.UserStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;
import lombok.Data;

@Data
@Schema(description = "Update user request")
public class UserUpdateParam implements Serializable {
  @Serial private static final long serialVersionUID = -6616249172773611157L;

  @Schema(description = "User ID")
  @NotBlank(message = "{validation.open_api.user_id.required}")
  private String id;

  @Schema(description = "Email")
  private String email;

  @Schema(description = "Phone number")
  private String phone;

  @Schema(description = "Avatar URL")
  private String avatar;

  @Schema(description = "Full name")
  @NotBlank(message = "{validation.open_api.full_name.required}")
  private String fullName;

  @Schema(description = "Nickname")
  private String nickName;

  @Schema(description = "ID card number")
  private String idCard;

  @Schema(description = "Address")
  private String address;

  @Schema(description = "Remark")
  private String remark;

  @Schema(description = "Expiration date")
  private LocalDate expireDate;

  @Schema(description = "Status")
  private UserStatus status;
}
