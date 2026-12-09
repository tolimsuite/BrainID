package cn.tolim.brainid.communal.message.sms.qiniu;

import cn.tolim.brainid.communal.jackjson.encrypt.JsonPropertyEncrypt;
import cn.tolim.brainid.communal.message.sms.SmsProviderConfig;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class QiNiuSmsProviderConfig extends SmsProviderConfig {
  public QiNiuSmsProviderConfig() {}

  @NotEmpty(message = "accessKey is required")
  private String accessKey;

  @JsonPropertyEncrypt
  @NotEmpty(message = "secretKey is required")
  private String secretKey;
}
