package cn.tolim.brainid.authentication.dingtalk;

import cn.tolim.brainid.authentication.core.client.IdentityProviderConfig;
import jakarta.validation.constraints.NotBlank;
import java.io.Serial;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class DingTalkIdentityProviderOAuth2Config extends IdentityProviderConfig {
  @Serial private static final long serialVersionUID = -6850223527422243076L;

  @NotBlank(message = "{validation.authentication.dingtalk_config.app_key.required}")
  private String appKey;

  @NotBlank(message = "{validation.authentication.oauth2_config.app_secret.required}")
  private String appSecret;

  private String corpId;
}
