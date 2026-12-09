package cn.tolim.brainid.mgt.endpoint;

import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.support.result.ApiRestResult;
import cn.tolim.brainid.support.security.constant.SecurityConstants;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import cn.tolim.brainid.support.security.userdetails.UserType;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

class CurrentSessionStatusEndpointTest {

  private final CurrentSessionStatusEndpoint endpoint = new CurrentSessionStatusEndpoint();

  @AfterEach
  void clearSecurityContext() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void reportsPasswordResetRequired() {
    UserDetails user =
        new UserDetails(
            "admin-1", "parsonbyte", "", UserType.ADMIN, true, true, true, true, List.of());
    user.setNeedChangePassword(true);
    SecurityContextHolder.getContext()
        .setAuthentication(
            new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities()));

    ApiRestResult<CurrentSessionStatusEndpoint.CurrentStatusResult> result =
        endpoint.getCurrentStatus();

    assertThat(result.getResult().getAuthenticated()).isTrue();
    assertThat(result.getResult().getStatus()).isEqualTo(SecurityConstants.REQUIRE_RESET_PASSWORD);
  }
}
