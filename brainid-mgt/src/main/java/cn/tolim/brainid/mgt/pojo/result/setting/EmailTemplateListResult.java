package cn.tolim.brainid.mgt.pojo.result.setting;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serial;
import java.io.Serializable;
import lombok.Data;

@Schema(description = "Email template list response")
@Data
public class EmailTemplateListResult implements Serializable {
  @Serial private static final long serialVersionUID = 6499437680155500022L;

  @Parameter(description = "Name")
  private String name;

  @Parameter(description = "Code")
  private String code;

  @Parameter(description = "Custom")
  private Boolean custom;

  @Parameter(description = "Details")
  private String description;

  @Parameter(description = "Content")
  private String content;
}
