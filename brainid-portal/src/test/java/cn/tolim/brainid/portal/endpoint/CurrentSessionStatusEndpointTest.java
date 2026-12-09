package cn.tolim.brainid.portal.endpoint;

import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.authentication.core.IdentityProviderType;
import cn.tolim.brainid.authentication.core.authentication.IdentityProviderNotBindAuthentication;
import cn.tolim.brainid.authentication.core.authentication.IdentityProviderUserDetails;
import cn.tolim.brainid.support.result.ApiRestResult;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

class CurrentSessionStatusEndpointTest {

  private final CurrentSessionStatusEndpoint endpoint = new CurrentSessionStatusEndpoint();

  @AfterEach
  void clearSecurityContext() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void reportsAnonymousSessionsAsUnauthenticated() {
    SecurityContextHolder.getContext()
        .setAuthentication(
            new AnonymousAuthenticationToken(
                "anonymous", "anonymous", List.of(new SimpleGrantedAuthority("ROLE_ANONYMOUS"))));

    ApiRestResult<CurrentSessionStatusEndpoint.CurrentStatusResult> result =
        endpoint.getCurrentStatus();

    assertThat(result.getResult().getAuthenticated()).isFalse();
    assertThat(result.getResult().getStatus()).isNull();
  }

  @Test
  void reportsIdentityProviderBindingRequired() {
    IdentityProviderUserDetails principal =
        IdentityProviderUserDetails.builder()
            .providerId("idp-1")
            .providerCode("feishu")
            .providerType(IdentityProviderType.FEISHU_OAUTH)
            .build();
    SecurityContextHolder.getContext()
        .setAuthentication(new IdentityProviderNotBindAuthentication(principal));

    ApiRestResult<CurrentSessionStatusEndpoint.CurrentStatusResult> result =
        endpoint.getCurrentStatus();

    assertThat(result.getResult().getAuthenticated()).isFalse();
    assertThat(result.getResult().getStatus())
        .isEqualTo(CurrentSessionStatusEndpoint.Status.require_bind_idp);
  }
}
