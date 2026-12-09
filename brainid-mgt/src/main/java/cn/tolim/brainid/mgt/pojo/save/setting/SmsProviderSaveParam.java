package cn.tolim.brainid.mgt.pojo.save.setting;

import cn.tolim.brainid.communal.entity.setting.config.SmsConfig;
import cn.tolim.brainid.communal.enums.Language;
import cn.tolim.brainid.communal.message.enums.SmsProvider;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.io.Serial;
import java.io.Serializable;
import java.util.List;
import java.util.Map;
import lombok.Data;

@Data
@Schema(description = "SMS verification service save request")
public class SmsProviderSaveParam implements Serializable {
  @Serial private static final long serialVersionUID = 4125843198392920166L;

  @Schema(description = "Provider")
  @NotNull(message = "SMS provider must not be empty")
  private SmsProvider provider;

  @Schema(description = "Configuration JSON")
  @NotNull(message = "Configuration must not be empty")
  private Map<String, Object> config;

  @Schema(description = "Language")
  @NotNull(message = "Language must not be empty")
  private Language language;

  @Schema(description = "SMS template configuration")
  @NotNull(message = "SMS template configuration must not be empty")
  private List<SmsConfig.TemplateConfig> templates;
}
