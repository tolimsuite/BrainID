package cn.tolim.brainid.identitysource.dingtalk;

import cn.tolim.brainid.communal.jackjson.encrypt.JsonPropertyEncrypt;
import cn.tolim.brainid.identitysource.core.IdentitySourceConfig;
import jakarta.validation.constraints.NotEmpty;
import java.io.Serial;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class DingTalkConfig extends IdentitySourceConfig {

  @Serial private static final long serialVersionUID = 8537679521873685897L;

  private String corpId;

  @NotEmpty(message = "{validation.identity_source.dingtalk_config.app_key.required}")
  private String appKey;

  @JsonPropertyEncrypt
  @NotEmpty(message = "{validation.identity_source.config.app_secret.required}")
  private String appSecret;

  @JsonPropertyEncrypt private String aesKey;

  @JsonPropertyEncrypt private String token;

  public DingTalkConfig() {}
}
