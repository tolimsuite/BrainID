package cn.tolim.brainid.authentication.mail.filter;

import static cn.tolim.brainid.support.exception.enums.ExceptionStatus.EX000102;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.authentication.core.IdentityProviderType;
import cn.tolim.brainid.authentication.core.authentication.OtpAuthentication;
import cn.tolim.brainid.communal.enums.MailType;
import cn.tolim.brainid.communal.enums.MessageNoticeChannel;
import cn.tolim.brainid.core.security.otp.OtpContextHelp;
import cn.tolim.brainid.support.exception.InfoValidityFailException;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.FactorGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;

class MailOtpAuthenticationFilterTest {

  private final UserDetailsService userDetailsService = mock(UserDetailsService.class);
  private final OtpContextHelp otpContextHelp = mock(OtpContextHelp.class);
  private final MailOtpAuthenticationFilter filter =
      new MailOtpAuthenticationFilter(userDetailsService, otpContextHelp);

  @Test
  void authenticatesWithValidMailCode() throws Exception {
    UserDetails userDetails = mock(UserDetails.class);
    when(userDetails.getAuthorities()).thenReturn(List.of());
    when(userDetails.isEnabled()).thenReturn(true);
    when(userDetails.isAccountNonLocked()).thenReturn(true);
    when(userDetails.isAccountNonExpired()).thenReturn(true);
    when(userDetails.isCredentialsNonExpired()).thenReturn(true);
    when(userDetailsService.loadUserByUsername("alice@example.com")).thenReturn(userDetails);
    when(otpContextHelp.checkOtp(
            MailType.LOGIN.getCode(), MessageNoticeChannel.MAIL, "alice@example.com", "123456"))
        .thenReturn(true);
    MockHttpServletRequest request = postRequest("alice@example.com", "123456");
    MockHttpServletResponse response = new MockHttpServletResponse();

    Authentication authentication = filter.attemptAuthentication(request, response);

    assertThat(authentication).isInstanceOf(OtpAuthentication.class);
    assertThat(authentication.getPrincipal()).isSameAs(userDetails);
    assertThat(((OtpAuthentication) authentication).getType())
        .isEqualTo(IdentityProviderType.MAIL.value());
    assertThat(authentication.isAuthenticated()).isTrue();
    assertThat(authentication.getAuthorities())
        .anyMatch(FactorGrantedAuthority.class::isInstance);
    assertThat(authentication.getAuthorities())
        .extracting(GrantedAuthority::getAuthority)
        .contains("FACTOR_MAIL");
  }

  @Test
  void rejectsInvalidMailCode() {
    when(otpContextHelp.checkOtp(
            MailType.LOGIN.getCode(), MessageNoticeChannel.MAIL, "alice@example.com", "000000"))
        .thenReturn(false);

    assertThatThrownBy(() -> filter.checkOtp("alice@example.com", "000000"))
        .isInstanceOf(InfoValidityFailException.class)
        .hasMessage(EX000102.getMessage());
  }

  @Test
  void returnsGenericFailureWhenRecipientIsMissing() throws Exception {
    MockHttpServletRequest request = postRequest(null, "123456");
    MockHttpServletResponse response = new MockHttpServletResponse();

    Authentication authentication = filter.attemptAuthentication(request, response);

    assertThat(authentication).isNull();
    assertThat(response.getStatus()).isEqualTo(400);
    assertThat(response.getContentAsString()).contains(EX000102.getCode());
    verify(userDetailsService, never()).loadUserByUsername(anyString());
  }

  @Test
  void rejectsDisabledMailOtpLogin() throws Exception {
    UserDetails disabled =
        User.withUsername("alice@example.com").password("secret").disabled(true).build();
    when(userDetailsService.loadUserByUsername("alice@example.com")).thenReturn(disabled);
    MockHttpServletRequest request = postRequest("alice@example.com", "123456");
    MockHttpServletResponse response = new MockHttpServletResponse();

    Authentication authentication = filter.attemptAuthentication(request, response);

    assertThat(authentication).isNull();
    assertThat(response.getStatus()).isEqualTo(400);
    verifyNoInteractions(otpContextHelp);
  }

  @Test
  void rejectsLockedMailOtpLogin() throws Exception {
    UserDetails locked =
        User.withUsername("alice@example.com").password("secret").accountLocked(true).build();
    when(userDetailsService.loadUserByUsername("alice@example.com")).thenReturn(locked);
    MockHttpServletRequest request = postRequest("alice@example.com", "123456");
    MockHttpServletResponse response = new MockHttpServletResponse();

    Authentication authentication = filter.attemptAuthentication(request, response);

    assertThat(authentication).isNull();
    assertThat(response.getStatus()).isEqualTo(400);
    verifyNoInteractions(otpContextHelp);
  }

  private MockHttpServletRequest postRequest(String recipient, String code) {
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/login/otp/mail");
    if (recipient != null) {
      request.addParameter("recipient", recipient);
    }
    if (code != null) {
      request.addParameter("code", code);
    }
    return request;
  }
}
