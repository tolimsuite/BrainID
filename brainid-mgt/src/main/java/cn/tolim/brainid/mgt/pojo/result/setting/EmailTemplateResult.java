package cn.tolim.brainid.mgt.pojo.result.setting;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serial;
import java.io.Serializable;
import lombok.Data;

@Data
@Schema(description = "Get email template")
public class EmailTemplateResult implements Serializable {
  @Serial private static final long serialVersionUID = 6499437680155500022L;

  @Parameter(description = "Name")
  private String name;

  @Parameter(description = "Sender")
  private String sender;

  @Parameter(description = "Subject")
  private String subject;

  @Parameter(description = "Content")
  private String content;

  @Parameter(description = "Description")
  private String desc;

  @Parameter(description = "Custom")
  private Boolean custom;
}
