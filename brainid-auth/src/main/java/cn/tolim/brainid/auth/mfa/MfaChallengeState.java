package cn.tolim.brainid.auth.mfa;

import cn.tolim.brainid.communal.enums.authn.MfaMethod;
import java.io.Serial;
import java.io.Serializable;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import lombok.Data;
import org.springframework.security.core.Authentication;

@Data
public class MfaChallengeState implements Serializable {

  @Serial private static final long serialVersionUID = -2323422058649459511L;

  private String challengeId;
  private Authentication authentication;
  private boolean rememberMe;
  private Instant expiresAt;
  private List<MfaMethod> methods = new ArrayList<>();
  private String pendingTotpSecret;
}
