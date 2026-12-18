package cn.tolim.brainid.mgt.pojo.result.setting;

import cn.tolim.brainid.communal.entity.setting.config.SmsConfig;
import cn.tolim.brainid.communal.message.enums.SmsProvider;
import cn.tolim.brainid.communal.message.sms.SmsProviderConfig;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serial;
import java.io.Serializable;
import java.util.List;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
@Schema(description = "SMS provider configuration response")
public class SmsProviderConfigResult implements Serializable {

  @Serial private static final long serialVersionUID = -2667374916357438335L;

  @Parameter(description = "Provider")
  private SmsProvider provider;

  @Parameter(description = "Parameter configuration")
  private SmsProviderConfig config;

  @Parameter(description = "Template configuration")
  private List<SmsConfig.TemplateConfig> templates;

  @Parameter(description = "Description")
  private String desc;

  @Parameter(description = "Enabled")
  private Boolean enabled;

  @Parameter(description = "Send language")
  private String language;
}
