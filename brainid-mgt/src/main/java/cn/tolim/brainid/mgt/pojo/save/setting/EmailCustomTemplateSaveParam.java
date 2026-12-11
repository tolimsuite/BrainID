package cn.tolim.brainid.mgt.pojo.save.setting;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import java.io.Serial;
import java.io.Serializable;
import lombok.Data;

@Data
@Schema(description = "Email template save request")
public class EmailCustomTemplateSaveParam implements Serializable {
  @Serial private static final long serialVersionUID = -4437284094645205715L;

  @Schema(description = "Sender")
  @NotBlank(message = "{validation.mgt.sender.required}")
  private String sender;

  @Schema(description = "Subject")
  @NotBlank(message = "{validation.mgt.email_subject.required}")
  private String subject;

  @Schema(description = "Content")
  @NotBlank(message = "{validation.mgt.email_content.required}")
  private String content;
}
