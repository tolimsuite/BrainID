package cn.tolim.brainid.mgt.pojo.result.setting;

import cn.tolim.brainid.communal.message.enums.MailProvider;
import cn.tolim.brainid.communal.message.enums.MailSafetyType;
import cn.tolim.brainid.communal.enums.Language;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serial;
import java.io.Serializable;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
@Schema(description = "Mail provider configuration response")
public class EmailProviderConfigResult implements Serializable {
  @Serial private static final long serialVersionUID = 8584300384703986791L;

  @Parameter(description = "SMTP address")
  private String smtpUrl;

  @Parameter(description = "Port")
  private Integer port;

  @Parameter(description = "Security validation")
  private MailSafetyType safetyType;

  @Parameter(description = "Username")
  private String username;

  @Parameter(description = "Secret")
  private String secret;

  @Parameter(description = "Configuration JSON")
  private String config;

  @Parameter(description = "Platform")
  private MailProvider provider;

  @Parameter(description = "Description")
  private String desc;

  @Parameter(description = "Enabled")
  private Boolean enabled;

  @Parameter(description = "Send language")
  private Language language;
}
