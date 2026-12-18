package cn.tolim.brainid.communal.message.mail;

import cn.tolim.brainid.communal.jackjson.encrypt.JsonPropertyEncrypt;
import cn.tolim.brainid.communal.enums.Language;
import cn.tolim.brainid.communal.message.enums.MailProvider;
import cn.tolim.brainid.communal.message.enums.MailSafetyType;
import cn.tolim.brainid.support.i18n.Messages;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class MailProviderConfig {
  public MailProviderConfig() {}

  public MailProviderConfig(
      MailProvider provider,
      String smtpUrl,
      Integer port,
      MailSafetyType safetyType,
      String username,
      String secret) {
    this.provider = provider;
    this.smtpUrl = smtpUrl;
    this.port = port;
    this.safetyType = safetyType;
    this.username = username;
    this.secret = secret;
  }

  @NotNull(message = "{validation.communal.mail_provider.platform.required}")
  private MailProvider provider;

  @NotEmpty(message = "{validation.communal.mail_provider.smtp_host.required}")
  private String smtpUrl;

  @NotNull(message = "{validation.communal.mail_provider.port.required}")
  private Integer port;

  @NotNull(message = "{validation.communal.mail_provider.security_mode.required}")
  private MailSafetyType safetyType;

  @NotEmpty(message = "{validation.communal.mail_provider.username.required}")
  private String username;

  @NotEmpty(message = "{validation.communal.mail_provider.password.required}")
  @JsonPropertyEncrypt
  private String secret;

  private Language language;
}
