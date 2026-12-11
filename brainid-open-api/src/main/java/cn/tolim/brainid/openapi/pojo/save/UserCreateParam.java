package cn.tolim.brainid.openapi.pojo.save;

import cn.tolim.brainid.communal.enums.MessageNoticeChannel;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;
import java.util.List;
import lombok.Data;

@Data
@Schema(description = "Create user request")
public class UserCreateParam implements Serializable {
  @Serial private static final long serialVersionUID = -6044649488381303849L;

  @Schema(description = "Organization")
  @NotBlank(message = "{validation.open_api.organization_id.required}")
  private String organizationId;

  @Schema(description = "Username")
  @NotBlank(message = "{validation.open_api.username.required}")
  private String username;

  @Schema(description = "Password")
  @NotBlank(message = "{validation.open_api.password.required}")
  private String password;

  @Email
  @Schema(description = "Email")
  private String email;

  @Schema(description = "Phone number")
  private String phone;

  @NotBlank(message = "{validation.open_api.full_name.required}")
  @Schema(description = "Full name")
  private String fullName;

  @Schema(description = "Nickname")
  private String nickName;

  @Schema(description = "Remark")
  private String remark;

  @Schema(description = "Expiration date")
  private LocalDate expireDate;

  @Schema(description = "Password initialization configuration")
  private PasswordInitializeConfig passwordInitializeConfig;

  @Data
  public static class PasswordInitializeConfig implements Serializable {

    @Schema(description = "Enable notification")
    private Boolean enableNotice = false;

    @Schema(description = "Message channel")
    private List<MessageNoticeChannel> noticeChannels;
  }
}
