package cn.tolim.brainid.authentication.core.filter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.authentication.core.IdentityProviderAuthenticationService;
import cn.tolim.brainid.authentication.core.IdentityProviderType;
import cn.tolim.brainid.authentication.core.authentication.IdentityProviderAuthentication;
import cn.tolim.brainid.authentication.core.client.RegisteredIdentityProviderClientRepository;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import cn.tolim.brainid.support.security.userdetails.UserType;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.FactorGrantedAuthority;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;

class AbstractIdentityProviderAuthenticationProcessingFilterTest {

  private final IdentityProviderAuthenticationService authenticationService =
      mock(IdentityProviderAuthenticationService.class);
  private final AbstractIdentityProviderAuthenticationProcessingFilter filter =
      new AbstractIdentityProviderAuthenticationProcessingFilter(
          request -> true,
          authenticationService,
          mock(RegisteredIdentityProviderClientRepository.class)) {};

  @Test
  void authenticatesIdentityProviderUserWithFactorAuthority() {
    UserDetails userDetails =
        new UserDetails("user-1", "alice", "", UserType.USER, true, true, true, true, List.of());
    when(authenticationService.getUserDetails("open-id", "provider-id"))
        .thenReturn(userDetails);

    Authentication authentication =
        filter.authenticate(
            "open-id",
            "provider-id",
            IdentityProviderType.FEISHU_OAUTH,
            new MockHttpServletRequest());

    assertThat(authentication).isInstanceOf(IdentityProviderAuthentication.class);
    assertThat(authentication.getAuthorities())
        .filteredOn(FactorGrantedAuthority.class::isInstance)
        .singleElement()
        .satisfies(
            authority ->
                assertThat(authority.getAuthority()).isEqualTo("FACTOR_FEISHU_OAUTH"));
  }

  @Test
  void rejectsDisabledIdentityProviderLogin() {
    UserDetails userDetails =
        new UserDetails("user-1", "alice", "", UserType.USER, false, true, true, true, List.of());
    when(authenticationService.getUserDetails("open-id", "provider-id"))
        .thenReturn(userDetails);

    assertThatThrownBy(
            () ->
                filter.authenticate(
                    "open-id",
                    "provider-id",
                    IdentityProviderType.FEISHU_OAUTH,
                    new MockHttpServletRequest()))
        .isInstanceOf(DisabledException.class);
  }

  @Test
  void rejectsLockedIdentityProviderLogin() {
    UserDetails userDetails =
        new UserDetails("user-1", "alice", "", UserType.USER, true, true, true, false, List.of());
    when(authenticationService.getUserDetails("open-id", "provider-id"))
        .thenReturn(userDetails);

    assertThatThrownBy(
            () ->
                filter.authenticate(
                    "open-id",
                    "provider-id",
                    IdentityProviderType.FEISHU_OAUTH,
                    new MockHttpServletRequest()))
        .isInstanceOf(LockedException.class);
  }
}
