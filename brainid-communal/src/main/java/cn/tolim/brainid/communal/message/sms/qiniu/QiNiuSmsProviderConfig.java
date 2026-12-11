package cn.tolim.brainid.communal.message.sms.qiniu;

import cn.tolim.brainid.communal.jackjson.encrypt.JsonPropertyEncrypt;
import cn.tolim.brainid.communal.message.sms.SmsProviderConfig;
import cn.tolim.brainid.support.i18n.Messages;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class QiNiuSmsProviderConfig extends SmsProviderConfig {
  public QiNiuSmsProviderConfig() {}

  @NotEmpty(message = "{validation.communal.qiniu_sms.access_key.required}")
  private String accessKey;

  @JsonPropertyEncrypt
  @NotEmpty(message = "{validation.communal.qiniu_sms.secret_key.required}")
  private String secretKey;
}
