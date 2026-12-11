package cn.tolim.brainid.mgt.pojo.update.user;

import cn.tolim.brainid.communal.enums.MessageNoticeChannel;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.io.Serial;
import java.io.Serializable;
import lombok.Data;

@Data
@Schema(description = "Prepare password change request")
public class PrepareChangePasswordRequest implements Serializable {

  @Serial private static final long serialVersionUID = 5681761697876754485L;

  @NotNull(message = "{validation.mgt.message_channel.required}")
  @Parameter(description = "Message channel")
  private MessageNoticeChannel channel;
}
