package cn.tolim.brainid.mgt.pojo.update.user;

import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serial;
import java.io.Serializable;
import lombok.Data;

@Data
@Schema(description = "Update User request")
public class UpdateUserInfoRequest implements Serializable {
  @Serial private static final long serialVersionUID = -6616249172773611157L;

  @Schema(description = "Full name")
  private String fullName;

  @Schema(description = "Nickname")
  private String nickName;

  @Schema(description = "Avatar")
  private String avatar;
}
