package cn.tolim.brainid.mgt.pojo.result.setting;

import cn.tolim.brainid.communal.enums.Language;
import cn.tolim.brainid.communal.enums.MessageCategory;
import cn.tolim.brainid.communal.enums.SmsType;
import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serial;
import java.io.Serializable;
import lombok.Data;

@Data
@Schema(description = "Get SMS template list")
public class SmsTemplateListResult implements Serializable {

  @Serial private static final long serialVersionUID = 5983857137670090984L;

  @Schema(description = "Name")
  private String name;

  @Schema(description = "Type")
  private SmsType type;

  @Schema(description = "Template type")
  private MessageCategory category;

  @Schema(description = "Content")
  private String content;

  @Schema(description = "Language")
  private Language language;
}
