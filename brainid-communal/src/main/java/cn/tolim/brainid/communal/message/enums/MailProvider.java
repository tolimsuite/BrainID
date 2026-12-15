package cn.tolim.brainid.communal.message.enums;

import cn.tolim.brainid.support.enums.BaseEnum;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.web.converter.EnumConvert;
import com.fasterxml.jackson.annotation.JsonValue;

public enum MailProvider implements BaseEnum {
  CUSTOMIZE("customize", null, null, null),

  TENCENT("tencent", "smtp.exmail.qq.com", 25, 465),

  ALIYUN("aliyun", "smtp.mxhichina.com", 25, 465),

  NETEASE("netease", "smtp.163.com", 25, 465);

  @JsonValue private final String code;

  private final String smtpUrl;

  private final Integer port;

  private final Integer sslPort;

  MailProvider(String code, String smtpUrl, Integer port, Integer sslPort) {
    this.code = code;
    this.smtpUrl = smtpUrl;
    this.port = port;
    this.sslPort = sslPort;
  }

  @Override
  public String getCode() {
    return code;
  }

  @Override
  public String getDesc() {
    return null;
  }

  public String getName() {
    return Messages.get("display.mail_provider." + code);
  }

  @EnumConvert
  public static MailProvider getType(String code) {
    MailProvider[] values = values();
    for (MailProvider status : values) {
      if (String.valueOf(status.getCode()).equals(code)) {
        return status;
      }
    }
    throw new NullPointerException(Messages.get("error.communal.enum.provider_not_found"));
  }

  public String getSmtpUrl() {
    return smtpUrl;
  }

  public Integer getPort() {
    return port;
  }

  public Integer getSslPort() {
    return sslPort;
  }

  @Override
  public String toString() {
    return this.code;
  }
}
