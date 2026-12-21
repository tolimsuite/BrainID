package cn.tolim.brainid.uc.pojo.request;

import cn.tolim.brainid.communal.enums.MessageNoticeChannel;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.io.Serial;
import java.io.Serializable;
import lombok.Data;

@Data
@Schema(description = "Change password request")
public class ChangePasswordRequest implements Serializable {

  @Serial private static final long serialVersionUID = 5681761697876754485L;

  @NotEmpty(message = "{validation.uc.new_password.required}")
  @Parameter(description = "New password")
  private String newPassword;

  @NotEmpty(message = "{validation.uc.verification_code.required}")
  @Parameter(description = "Verification code")
  private String verifyCode;

  @NotNull(message = "{validation.uc.channel.required}")
  @Parameter(description = "Message channel")
  private MessageNoticeChannel channel;
}
