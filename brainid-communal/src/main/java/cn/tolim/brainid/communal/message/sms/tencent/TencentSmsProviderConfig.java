package cn.tolim.brainid.communal.message.sms.tencent;

import cn.tolim.brainid.communal.jackjson.encrypt.JsonPropertyEncrypt;
import cn.tolim.brainid.communal.message.sms.SmsProviderConfig;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class TencentSmsProviderConfig extends SmsProviderConfig {
  public TencentSmsProviderConfig() {}

  @NotEmpty(message = "SecretId is required")
  private String secretId;

  @JsonPropertyEncrypt
  @NotEmpty(message = "SecretKey is required")
  private String secretKey;

  @NotEmpty(message = "SMS application ID is required")
  private String sdkAppId;

  @NotEmpty(message = "SMS signature is required")
  private String signName;

  @NotEmpty(message = "Region is required")
  private String region;
}
