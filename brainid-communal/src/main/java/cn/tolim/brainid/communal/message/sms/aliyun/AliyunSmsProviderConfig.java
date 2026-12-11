package cn.tolim.brainid.communal.message.sms.aliyun;

import cn.tolim.brainid.communal.jackjson.encrypt.JsonPropertyEncrypt;
import cn.tolim.brainid.communal.message.sms.SmsProviderConfig;
import cn.tolim.brainid.support.i18n.Messages;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class AliyunSmsProviderConfig extends SmsProviderConfig {
  public AliyunSmsProviderConfig() {}

  @NotEmpty(message = "{validation.communal.aliyun_sms.access_key_id.required}")
  private String accessKeyId;

  @JsonPropertyEncrypt
  @NotEmpty(message = "{validation.communal.aliyun_sms.access_key_secret.required}")
  private String accessKeySecret;

  @NotEmpty(message = "{validation.communal.aliyun_sms.sign_name.required}")
  private String signName;
}
