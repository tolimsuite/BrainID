package cn.tolim.brainid.mgt.pojo.update.account;

import cn.tolim.brainid.communal.enums.MessageNoticeChannel;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import java.io.Serial;
import java.io.Serializable;
import java.util.List;
import lombok.Data;

@Data
@Schema(description = "Password reset request")
public class ResetPasswordParam implements Serializable {
  @Serial private static final long serialVersionUID = -6616249172773611157L;

  @Schema(description = "User ID")
  @NotBlank(message = "{validation.mgt.user_id.required}")
  private String id;

  @Schema(description = "Password")
  @NotBlank(message = "{validation.mgt.password.required}")
  private String password;

  @Schema(description = "Password reset configuration")
  private PasswordResetConfig passwordResetConfig;

  @Data
  public static class PasswordResetConfig implements Serializable {

    @Schema(description = "Enable notification")
    private Boolean enableNotice;

    @Schema(description = "Message channel")
    private List<MessageNoticeChannel> noticeChannels;
  }
}
