package cn.tolim.brainid.communal.message.sms.aliyun;

import cn.tolim.brainid.communal.jackjson.encrypt.JsonPropertyEncrypt;
import cn.tolim.brainid.communal.message.sms.SmsProviderConfig;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class AliyunSmsProviderConfig extends SmsProviderConfig {
  public AliyunSmsProviderConfig() {}

  @NotEmpty(message = "accessKeyId is required")
  private String accessKeyId;

  @JsonPropertyEncrypt
  @NotEmpty(message = "accessKeySecret is required")
  private String accessKeySecret;

  @NotEmpty(message = "signName is required")
  private String signName;
}
