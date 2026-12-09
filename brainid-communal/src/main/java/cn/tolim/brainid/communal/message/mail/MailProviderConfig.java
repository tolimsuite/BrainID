package cn.tolim.brainid.communal.message.mail;

import cn.tolim.brainid.communal.jackjson.encrypt.JsonPropertyEncrypt;
import cn.tolim.brainid.communal.message.enums.MailProvider;
import cn.tolim.brainid.communal.message.enums.MailSafetyType;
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

  @NotNull(message = "Platform is required")
  private MailProvider provider;

  @NotEmpty(message = "SMTP host is required")
  private String smtpUrl;

  @NotNull(message = "Port is required")
  private Integer port;

  @NotNull(message = "Security mode is required")
  private MailSafetyType safetyType;

  @NotEmpty(message = "Username is required")
  private String username;

  @NotEmpty(message = "Password is required")
  @JsonPropertyEncrypt
  private String secret;
}
