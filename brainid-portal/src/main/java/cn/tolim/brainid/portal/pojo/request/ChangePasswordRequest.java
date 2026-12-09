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

  @NotEmpty(message = "New password must not be empty")
  @Parameter(description = "New password")
  private String newPassword;

  @NotEmpty(message = "Verification code must not be empty")
  @Parameter(description = "Verification code")
  private String verifyCode;

  @NotNull(message = "Message channel must not be empty")
  @Parameter(description = "Message channel")
  private MessageNoticeChannel channel;
}
