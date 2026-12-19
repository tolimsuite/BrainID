package cn.tolim.brainid.authentication.sms.filter;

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
import cn.tolim.brainid.communal.enums.MessageNoticeChannel;
import cn.tolim.brainid.communal.enums.SmsType;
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

class SmsOtpAuthenticationFilterTest {

  private final UserDetailsService userDetailsService = mock(UserDetailsService.class);
  private final OtpContextHelp otpContextHelp = mock(OtpContextHelp.class);
  private final SmsOtpAuthenticationFilter filter =
      new SmsOtpAuthenticationFilter(userDetailsService, otpContextHelp);

  @Test
  void authenticatesWithValidSmsCode() throws Exception {
    UserDetails userDetails = mock(UserDetails.class);
    when(userDetails.getAuthorities()).thenReturn(List.of());
    when(userDetails.isEnabled()).thenReturn(true);
    when(userDetails.isAccountNonLocked()).thenReturn(true);
    when(userDetails.isAccountNonExpired()).thenReturn(true);
    when(userDetails.isCredentialsNonExpired()).thenReturn(true);
    when(userDetailsService.loadUserByUsername("13800138000")).thenReturn(userDetails);
    when(otpContextHelp.checkOtp(
            SmsType.LOGIN.getCode(), MessageNoticeChannel.SMS, "13800138000", "123456"))
        .thenReturn(true);
    MockHttpServletRequest request = postRequest("13800138000", "123456");
    MockHttpServletResponse response = new MockHttpServletResponse();

    Authentication authentication = filter.attemptAuthentication(request, response);

    assertThat(authentication).isInstanceOf(OtpAuthentication.class);
    assertThat(authentication.getPrincipal()).isSameAs(userDetails);
    assertThat(((OtpAuthentication) authentication).getType())
        .isEqualTo(IdentityProviderType.SMS.value());
    assertThat(authentication.isAuthenticated()).isTrue();
    assertThat(authentication.getAuthorities())
        .anyMatch(FactorGrantedAuthority.class::isInstance);
    assertThat(authentication.getAuthorities())
        .extracting(GrantedAuthority::getAuthority)
        .contains("FACTOR_SMS");
  }

  @Test
  void rejectsInvalidSmsCode() {
    when(otpContextHelp.checkOtp(
            SmsType.LOGIN.getCode(), MessageNoticeChannel.SMS, "13800138000", "000000"))
        .thenReturn(false);

    assertThatThrownBy(() -> filter.checkOtp("13800138000", "000000"))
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
  void rejectsDisabledSmsOtpLogin() throws Exception {
    UserDetails disabled =
        User.withUsername("13800138000").password("secret").disabled(true).build();
    when(userDetailsService.loadUserByUsername("13800138000")).thenReturn(disabled);
    MockHttpServletRequest request = postRequest("13800138000", "123456");
    MockHttpServletResponse response = new MockHttpServletResponse();

    Authentication authentication = filter.attemptAuthentication(request, response);

    assertThat(authentication).isNull();
    assertThat(response.getStatus()).isEqualTo(400);
    verifyNoInteractions(otpContextHelp);
  }

  @Test
  void rejectsLockedSmsOtpLogin() throws Exception {
    UserDetails locked =
        User.withUsername("13800138000").password("secret").accountLocked(true).build();
    when(userDetailsService.loadUserByUsername("13800138000")).thenReturn(locked);
    MockHttpServletRequest request = postRequest("13800138000", "123456");
    MockHttpServletResponse response = new MockHttpServletResponse();

    Authentication authentication = filter.attemptAuthentication(request, response);

    assertThat(authentication).isNull();
    assertThat(response.getStatus()).isEqualTo(400);
    verifyNoInteractions(otpContextHelp);
  }

  private MockHttpServletRequest postRequest(String recipient, String code) {
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/login/otp/sms");
    if (recipient != null) {
      request.addParameter("recipient", recipient);
    }
    if (code != null) {
      request.addParameter("code", code);
    }
    return request;
  }
}
