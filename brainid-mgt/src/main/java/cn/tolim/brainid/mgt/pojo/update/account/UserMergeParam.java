package cn.tolim.brainid.mgt.pojo.update.account;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import java.io.Serial;
import java.io.Serializable;
import lombok.Data;

@Data
@Schema(description = "Merge user request")
public class UserMergeParam implements Serializable {
  @Serial private static final long serialVersionUID = 5306451347342515921L;

  @Schema(description = "Source user ID; the account will be deleted after merging")
  @NotBlank(message = "{validation.mgt.user_id.required}")
  private String sourceUserId;

  @Schema(description = "Target user ID; the account will be kept")
  @NotBlank(message = "{validation.mgt.user_id.required}")
  private String targetUserId;
}

