package cn.tolim.brainid.mgt.endpoint;

import static cn.tolim.brainid.communal.constant.SessionConstants.CURRENT_STATUS;
import static cn.tolim.brainid.support.security.constant.SecurityConstants.REQUIRE_RESET_PASSWORD;

import cn.tolim.brainid.mgt.authentication.AuthenticationTrustResolverImpl;
import cn.tolim.brainid.support.result.ApiRestResult;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serializable;
import lombok.Builder;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationTrustResolver;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@RestController
@RequestMapping
public class CurrentSessionStatusEndpoint {
  private final AuthenticationTrustResolver delegate = new AuthenticationTrustResolverImpl();

  @GetMapping(value = CURRENT_STATUS)
  public ApiRestResult<CurrentStatusResult> getCurrentStatus() {
    CurrentStatusResult.CurrentStatusResultBuilder builder = CurrentStatusResult.builder();
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    builder.authenticated(authentication.isAuthenticated());
    if (delegate.isAnonymous(authentication)) {
      builder.authenticated(false);
    }
    if (authentication.getPrincipal() instanceof UserDetails details
        && Boolean.TRUE.equals(details.getNeedChangePassword())) {
      builder.status(REQUIRE_RESET_PASSWORD);
    }
    return ApiRestResult.ok(builder.build());
  }

  @Data
  @Builder
  @Schema(description = "Current status response")
  public static class CurrentStatusResult implements Serializable {

    private Boolean authenticated;

    private String status;
  }
}
