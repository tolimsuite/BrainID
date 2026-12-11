package cn.tolim.brainid.auth.endpoint;

import static cn.tolim.brainid.communal.constant.SessionConstants.CURRENT_STATUS;

import cn.tolim.brainid.auth.authentication.SsoAuthenticationTrustResolver;
import cn.tolim.brainid.authentication.core.authentication.IdentityProviderNotBindAuthentication;
import cn.tolim.brainid.support.result.ApiRestResult;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serial;
import java.io.Serializable;
import lombok.Builder;
import lombok.Data;
import org.springframework.security.authentication.AuthenticationTrustResolver;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping
public class CurrentSessionStatusEndpoint {

  private final AuthenticationTrustResolver authenticationTrustResolver =
      new SsoAuthenticationTrustResolver();

  @GetMapping(CURRENT_STATUS)
  protected ApiRestResult<CurrentStatusResult> getCurrentStatus() {
    CurrentStatusResult.CurrentStatusResultBuilder builder = CurrentStatusResult.builder();
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    builder.authenticated(authentication.isAuthenticated());
    if (authenticationTrustResolver.isAnonymous(authentication)) {
      builder.authenticated(false);
    }
    if (authentication instanceof IdentityProviderNotBindAuthentication) {
      builder.status(Status.require_bind_idp);
    }
    if (authentication.getPrincipal() instanceof UserDetails details
        && Boolean.TRUE.equals(details.getNeedChangePassword())) {
      builder.status(Status.require_reset_password);
    }
    return ApiRestResult.ok(builder.build());
  }

  @Data
  @Builder
  @Schema(description = "Current session status response")
  public static class CurrentStatusResult implements Serializable {
    @Serial private static final long serialVersionUID = -4024012511952883841L;

    @Schema(description = "Whether the session is authenticated")
    private Boolean authenticated;

    @Schema(description = "Session status")
    private Status status;
  }

  public enum Status {
    require_bind_idp,
    require_reset_password
  }
}
