package cn.tolim.brainid.communal.message.sms.tencent;

import cn.tolim.brainid.communal.jackjson.encrypt.JsonPropertyEncrypt;
import cn.tolim.brainid.communal.message.sms.SmsProviderConfig;
import cn.tolim.brainid.support.i18n.Messages;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class TencentSmsProviderConfig extends SmsProviderConfig {
  public TencentSmsProviderConfig() {}

  @NotEmpty(message = "{validation.communal.tencent_sms.secret_id.required}")
  private String secretId;

  @JsonPropertyEncrypt
  @NotEmpty(message = "{validation.communal.tencent_sms.secret_key.required}")
  private String secretKey;

  @NotEmpty(message = "{validation.communal.tencent_sms.app_id.required}")
  private String sdkAppId;

  @NotEmpty(message = "{validation.communal.tencent_sms.sign.required}")
  private String signName;

  @NotEmpty(message = "{validation.communal.tencent_sms.region.required}")
  private String region;
}
