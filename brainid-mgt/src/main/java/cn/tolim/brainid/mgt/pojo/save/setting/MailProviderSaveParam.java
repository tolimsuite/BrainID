package cn.tolim.brainid.mgt.pojo.save.setting;

import cn.tolim.brainid.communal.message.enums.MailProvider;
import cn.tolim.brainid.communal.message.enums.MailSafetyType;
import cn.tolim.brainid.communal.enums.Language;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.io.Serial;
import java.io.Serializable;
import lombok.Data;

@Data
@Schema(description = "Mail provider save request")
public class MailProviderSaveParam implements Serializable {
  @Serial private static final long serialVersionUID = -6723117700517052520L;

  @Schema(description = "Provider")
  @NotNull(message = "{validation.mgt.mail_provider.required}")
  private MailProvider provider;

  @Schema(description = "SMTP address")
  private String smtpUrl;

  @Schema(description = "Port")
  private Integer port;

  @Schema(description = "Security validation")
  private MailSafetyType safetyType;

  @Schema(description = "Username")
  private String username;

  @Schema(description = "Password")
  private String secret;

  @Schema(description = "Send language")
  @NotNull(message = "{validation.mgt.language.required}")
  private Language language;
}
