package cn.tolim.brainid.identitysource.feishu;

import cn.tolim.brainid.communal.jackjson.encrypt.JsonPropertyEncrypt;
import cn.tolim.brainid.identitysource.core.IdentitySourceConfig;
import jakarta.validation.constraints.NotEmpty;
import java.io.Serial;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class FeiShuConfig extends IdentitySourceConfig {

  @Serial private static final long serialVersionUID = -834514351515253275L;

  @NotEmpty(message = "{validation.identity_source.feishu_config.app_id.required}")
  private String appId;

  @JsonPropertyEncrypt
  @NotEmpty(message = "{validation.identity_source.config.app_secret.required}")
  private String appSecret;

  @JsonPropertyEncrypt private String encryptKey;

  @JsonPropertyEncrypt private String verificationToken;

  public FeiShuConfig() {}
}
