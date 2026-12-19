package cn.tolim.brainid.authentication.sms.filter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doThrow;

import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.enums.MessageNoticeChannel;
import cn.tolim.brainid.communal.enums.SmsType;
import cn.tolim.brainid.communal.exception.OtpSendException;
import cn.tolim.brainid.communal.exception.OtpSendTooFrequentlyException;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.core.security.otp.OtpContextHelp;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.util.PhoneUtils;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class SendSmsOtpFilterTest {

  private static final String PHONE = "13800138000";

  private final UserRepository userRepository = mock(UserRepository.class);
  private final OtpContextHelp otpContextHelp = mock(OtpContextHelp.class);
  private final SendSmsOtpFilter filter = new SendSmsOtpFilter(userRepository, otpContextHelp);

  @Test
  void sendsCodeForExistingPhone() throws Exception {
    when(userRepository.findByPhone(PhoneUtils.getPhoneNumber(PHONE)))
        .thenReturn(Optional.of(mock(UserEntity.class)));
    MockHttpServletResponse response = new MockHttpServletResponse();

    filter.sendOtp(response, PHONE);

    verify(otpContextHelp).sendOtp(PHONE, SmsType.LOGIN.getCode(), MessageNoticeChannel.SMS);
    assertThat(response.getContentAsString()).contains("\"success\":true");
  }

  @Test
  void skipsCodeForUnknownPhone() throws Exception {
    when(userRepository.findByPhone(PhoneUtils.getPhoneNumber(PHONE))).thenReturn(Optional.empty());
    MockHttpServletResponse response = new MockHttpServletResponse();

    filter.sendOtp(response, PHONE);

    verifyNoInteractions(otpContextHelp);
    assertThat(response.getContentAsString()).contains("\"success\":true");
  }

  @Test
  void rejectsInvalidPhoneWithoutLookingUpUser() throws Exception {
    MockHttpServletResponse response = new MockHttpServletResponse();

    filter.sendOtp(response, "12345");

    assertThat(response.getContentAsString())
        .contains(Messages.get("error.authentication.sms.invalid_phone_number"));
    verifyNoInteractions(userRepository, otpContextHelp);
  }

  @Test
  void returnsGenericSuccessForUnknownPhone() throws Exception {
    when(userRepository.findByPhone(PhoneUtils.getPhoneNumber(PHONE))).thenReturn(Optional.empty());
    MockHttpServletRequest request =
        new MockHttpServletRequest("POST", SendSmsOtpFilter.LOGIN_SMS_SEND);
    request.addParameter("recipient", PHONE);
    MockHttpServletResponse response = new MockHttpServletResponse();

    filter.doFilter(request, response, new MockFilterChain());

    assertThat(response.getStatus()).isEqualTo(200);
    assertThat(response.getContentAsString()).contains("\"success\":true");
    verify(userRepository).findByPhone(PhoneUtils.getPhoneNumber(PHONE));
    verify(otpContextHelp, never())
        .sendOtp(PHONE, SmsType.LOGIN.getCode(), MessageNoticeChannel.SMS);
  }

  @Test
  void returnsGenericSuccessWhenSmsOtpSendIsThrottled() throws Exception {
    when(userRepository.findByPhone(PhoneUtils.getPhoneNumber(PHONE)))
        .thenReturn(Optional.of(mock(UserEntity.class)));
    doThrow(new OtpSendTooFrequentlyException("too frequent"))
        .when(otpContextHelp)
        .sendOtp(PHONE, SmsType.LOGIN.getCode(), MessageNoticeChannel.SMS);
    MockHttpServletResponse response = new MockHttpServletResponse();

    filter.sendOtp(response, PHONE);

    assertThat(response.getStatus()).isEqualTo(200);
    assertThat(response.getContentAsString()).contains("\"success\":true");
  }

  @Test
  void propagatesSmsOtpSendFailuresOtherThanThrottling() {
    when(userRepository.findByPhone(PhoneUtils.getPhoneNumber(PHONE)))
        .thenReturn(Optional.of(mock(UserEntity.class)));
    doThrow(new OtpSendException("sms down"))
        .when(otpContextHelp)
        .sendOtp(PHONE, SmsType.LOGIN.getCode(), MessageNoticeChannel.SMS);
    MockHttpServletResponse response = new MockHttpServletResponse();

    assertThatThrownBy(() -> filter.sendOtp(response, PHONE))
        .isInstanceOf(OtpSendException.class);
  }
}
