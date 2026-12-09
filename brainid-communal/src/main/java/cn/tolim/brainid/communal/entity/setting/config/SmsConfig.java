package cn.tolim.brainid.communal.entity.setting.config;

import cn.tolim.brainid.communal.enums.Language;
import cn.tolim.brainid.communal.enums.SmsType;
import cn.tolim.brainid.communal.message.enums.SmsProvider;
import cn.tolim.brainid.communal.message.sms.SmsProviderConfig;
import io.swagger.v3.oas.annotations.Parameter;
import java.io.Serial;
import java.io.Serializable;
import java.util.List;
import lombok.Data;

@Data
public class SmsConfig implements Serializable {

  @Serial private static final long serialVersionUID = 5293005308937620292L;

  private SmsProvider provider;

  private Language language;

  private SmsProviderConfig config;

  private List<TemplateConfig> templates;

  public SmsConfig() {}

  @Data
  public static class TemplateConfig implements Serializable {

    @Serial private static final long serialVersionUID = 2801844583775238689L;

    @Parameter(description = "SMS type")
    private SmsType type;

    @Parameter(description = "Template ID/CODE")
    private String code;

    public TemplateConfig() {}
  }
}
