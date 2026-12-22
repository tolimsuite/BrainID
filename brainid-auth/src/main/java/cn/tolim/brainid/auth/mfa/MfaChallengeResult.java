package cn.tolim.brainid.auth.mfa;

import cn.tolim.brainid.communal.enums.authn.MfaMethod;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;
import lombok.Data;

@Data
@Schema(description = "Pending MFA challenge")
public class MfaChallengeResult {

  @Schema(description = "Available MFA methods")
  private List<MfaMethod> methods;

  @Schema(description = "Whether a TOTP credential is bound")
  private Boolean totpBound;

  @Schema(description = "Challenge expiration time")
  private Instant expiresAt;

  @Schema(description = "Whether this challenge is part of an IdP popup flow")
  private Boolean bindRedirect;
}
