package cn.tolim.brainid.authentication.core.authentication;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.authentication.core.IdentityProviderAuthenticationService;
import cn.tolim.brainid.authentication.core.IdentityProviderType;
import cn.tolim.brainid.support.enums.SecretType;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import cn.tolim.brainid.support.security.userdetails.UserType;
import cn.tolim.brainid.support.util.AesUtils;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

class IdentityProviderAuthenticationProviderTest {

  private final UserDetailsService userDetailsService = mock(UserDetailsService.class);
  private final IdentityProviderAuthenticationService identityProviderAuthenticationService =
      mock(IdentityProviderAuthenticationService.class);
  private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
  private final IdentityProviderAuthenticationProvider provider =
      new IdentityProviderAuthenticationProvider(
          userDetailsService, identityProviderAuthenticationService, passwordEncoder);
  private final String secret = AesUtils.generateKey();

  @BeforeEach
  void setUp() {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.getSession().setAttribute(SecretType.LOGIN.getKey(), secret);
    RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    IdentityProviderUserDetails idpDetails =
        IdentityProviderUserDetails.builder()
            .openId("open-id")
            .providerId("provider-id")
            .providerType(IdentityProviderType.FEISHU_OAUTH)
            .build();
    SecurityContextHolder.getContext()
        .setAuthentication(new IdentityProviderNotBindAuthentication(idpDetails));
  }

  @AfterEach
  void tearDown() {
    SecurityContextHolder.clearContext();
    RequestContextHolder.resetRequestAttributes();
  }

  @Test
  void rejectsDisabledAccountBeforeBinding() {
    UserDetails disabled =
        new UserDetails("user-1", "alice", "encoded", UserType.USER, false, true, true, true, List.of());
    when(userDetailsService.loadUserByUsername("alice")).thenReturn(disabled);
    when(passwordEncoder.matches("password", "encoded")).thenReturn(true);

    assertThatThrownBy(() -> provider.authenticate(bindAuthentication("password")))
        .isInstanceOf(DisabledException.class);

    verify(identityProviderAuthenticationService, never()).checkIdpUserIsExistBind(anyString(), anyString());
    verify(identityProviderAuthenticationService, never()).bindUserIdp(any(), any());
  }

  @Test
  void rejectsLockedAccountBeforeBinding() {
    UserDetails locked =
        new UserDetails("user-1", "alice", "encoded", UserType.USER, true, true, true, false, List.of());
    when(userDetailsService.loadUserByUsername("alice")).thenReturn(locked);
    when(passwordEncoder.matches("password", "encoded")).thenReturn(true);

    assertThatThrownBy(() -> provider.authenticate(bindAuthentication("password")))
        .isInstanceOf(LockedException.class);

    verify(identityProviderAuthenticationService, never()).checkIdpUserIsExistBind(anyString(), anyString());
    verify(identityProviderAuthenticationService, never()).bindUserIdp(any(), any());
  }

  private IdentityProviderBindAuthentication bindAuthentication(String password) {
    return new IdentityProviderBindAuthentication(
        "alice", AesUtils.encrypt(password, secret));
  }
}
