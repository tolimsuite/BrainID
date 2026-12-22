package cn.tolim.brainid.auth.mfa;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "TOTP enrollment details")
public class MfaTotpSetupResult {

  @Schema(description = "Whether a TOTP credential is already bound")
  private Boolean bound;

  @Schema(description = "Base32 encoded TOTP secret, returned once during enrollment")
  private String secret;

  @Schema(description = "authenticator URI")
  private String otpauthUri;
}
