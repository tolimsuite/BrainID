package cn.tolim.brainid.authentication.mail.filter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doThrow;

import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.enums.MailType;
import cn.tolim.brainid.communal.enums.MessageNoticeChannel;
import cn.tolim.brainid.communal.exception.OtpSendException;
import cn.tolim.brainid.communal.exception.OtpSendTooFrequentlyException;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.core.security.otp.OtpContextHelp;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class SendMailOtpFilterTest {

  private final UserRepository userRepository = mock(UserRepository.class);
  private final OtpContextHelp otpContextHelp = mock(OtpContextHelp.class);
  private final SendMailOtpFilter filter = new SendMailOtpFilter(userRepository, otpContextHelp);

  @Test
  void sendsCodeForExistingMail() {
    when(userRepository.findByEmail("alice@example.com"))
        .thenReturn(Optional.of(mock(UserEntity.class)));

    boolean sent = filter.sendOtp("alice@example.com");

    assertThat(sent).isTrue();
    verify(otpContextHelp)
        .sendOtp("alice@example.com", MailType.LOGIN.getCode(), MessageNoticeChannel.MAIL);
  }

  @Test
  void skipsCodeForUnknownMail() {
    when(userRepository.findByEmail("unknown@example.com")).thenReturn(Optional.empty());

    boolean sent = filter.sendOtp("unknown@example.com");

    assertThat(sent).isFalse();
    verifyNoInteractions(otpContextHelp);
  }

  @Test
  void returnsGenericSuccessForUnknownMail() throws Exception {
    when(userRepository.findByEmail("unknown@example.com")).thenReturn(Optional.empty());
    MockHttpServletRequest request =
        new MockHttpServletRequest("POST", SendMailOtpFilter.LOGIN_MAIL_SEND);
    request.addParameter("recipient", "unknown@example.com");
    MockHttpServletResponse response = new MockHttpServletResponse();

    filter.doFilter(request, response, new MockFilterChain());

    assertThat(response.getStatus()).isEqualTo(200);
    assertThat(response.getContentAsString()).contains("\"success\":true");
    verify(userRepository).findByEmail("unknown@example.com");
    verify(otpContextHelp, never())
        .sendOtp("unknown@example.com", MailType.LOGIN.getCode(), MessageNoticeChannel.MAIL);
  }

  @Test
  void returnsGenericSuccessWhenMailOtpSendIsThrottled() throws Exception {
    when(userRepository.findByEmail("alice@example.com"))
        .thenReturn(Optional.of(mock(UserEntity.class)));
    doThrow(new OtpSendTooFrequentlyException("too frequent"))
        .when(otpContextHelp)
        .sendOtp("alice@example.com", MailType.LOGIN.getCode(), MessageNoticeChannel.MAIL);
    MockHttpServletRequest request =
        new MockHttpServletRequest("POST", SendMailOtpFilter.LOGIN_MAIL_SEND);
    request.addParameter("recipient", "alice@example.com");
    MockHttpServletResponse response = new MockHttpServletResponse();

    filter.doFilter(request, response, new MockFilterChain());

    assertThat(response.getStatus()).isEqualTo(200);
    assertThat(response.getContentAsString()).contains("\"success\":true");
  }

  @Test
  void propagatesMailOtpSendFailuresOtherThanThrottling() {
    when(userRepository.findByEmail("alice@example.com"))
        .thenReturn(Optional.of(mock(UserEntity.class)));
    doThrow(new OtpSendException("smtp down"))
        .when(otpContextHelp)
        .sendOtp("alice@example.com", MailType.LOGIN.getCode(), MessageNoticeChannel.MAIL);

    assertThatThrownBy(() -> filter.sendOtp("alice@example.com"))
        .isInstanceOf(OtpSendException.class);
  }
}
