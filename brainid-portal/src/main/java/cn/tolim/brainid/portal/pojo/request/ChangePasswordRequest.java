package cn.tolim.brainid.portal.pojo.request;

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

  @NotEmpty(message = "{validation.portal.new_password.required}")
  @Parameter(description = "New password")
  private String newPassword;

  @NotEmpty(message = "{validation.portal.verification_code.required}")
  @Parameter(description = "Verification code")
  private String verifyCode;

  @NotNull(message = "{validation.portal.channel.required}")
  @Parameter(description = "Message channel")
  private MessageNoticeChannel channel;
}
