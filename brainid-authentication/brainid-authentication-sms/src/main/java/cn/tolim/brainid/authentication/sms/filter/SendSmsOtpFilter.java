package cn.tolim.brainid.authentication.sms.filter;

import static cn.tolim.brainid.communal.enums.MessageNoticeChannel.SMS;
import static cn.tolim.brainid.support.security.constant.SecurityConstants.LOGIN_PATH;
import static cn.tolim.brainid.support.util.PhoneUtils.isPhoneValidate;

import cn.tolim.brainid.authentication.sms.constant.SmsOtpAuthenticationConstants;
import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.enums.SmsType;
import cn.tolim.brainid.communal.exception.OtpSendTooFrequentlyException;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.core.security.otp.OtpContextHelp;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.result.ApiRestResult;
import cn.tolim.brainid.support.util.HttpResponseUtils;
import cn.tolim.brainid.support.util.PhoneUtils;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Optional;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

public class SendSmsOtpFilter extends OncePerRequestFilter {

  private static final Logger logger = LoggerFactory.getLogger(SendSmsOtpFilter.class);

  public static final String LOGIN_SMS_SEND = LOGIN_PATH + "/sms/send";

  public static final RequestMatcher SMS_SEND_OPT_MATCHER =
      PathPatternRequestMatcher.pathPattern(HttpMethod.POST, LOGIN_SMS_SEND);

  @Override
  protected void doFilterInternal(
      @NonNull HttpServletRequest request,
      @NonNull HttpServletResponse response,
      @NonNull FilterChain filterChain)
      throws ServletException, IOException {
    if (!getRequestMatcher().matches(request)) {
      filterChain.doFilter(request, response);
      return;
    }
    String recipient = request.getParameter(SmsOtpAuthenticationConstants.RECIPIENT_KEY);
    if (StringUtils.isNotBlank(recipient)) {
      sendOtp(response, recipient);
      return;
    }
    HttpResponseUtils.flushResponseJson(response, HttpStatus.OK.value(), ApiRestResult.ok());
  }

  public static RequestMatcher getRequestMatcher() {
    return SMS_SEND_OPT_MATCHER;
  }

  public void sendOtp(HttpServletResponse response, String recipient) {
    if (!isPhoneValidate(recipient)) {
      HttpResponseUtils.flushResponseJson(
          response,
          HttpStatus.OK.value(),
          ApiRestResult.err()
              .message(Messages.get("error.authentication.sms.invalid_phone_number")));
      return;
    }
    Optional<UserEntity> user = userRepository.findByPhone(PhoneUtils.getPhoneNumber(recipient));
    if (user.isPresent()) {
      try {
        otpContextHelp.sendOtp(recipient, SmsType.LOGIN.getCode(), SMS);
      } catch (OtpSendTooFrequentlyException e) {
        logger.debug(Messages.get("error.core.otp.send_too_frequently"));
      }
    }
    HttpResponseUtils.flushResponseJson(response, HttpStatus.OK.value(), ApiRestResult.ok());
  }

  private final UserRepository userRepository;
  private final OtpContextHelp otpContextHelp;

  public SendSmsOtpFilter(UserRepository userRepository, OtpContextHelp otpContextHelp) {
    this.userRepository = userRepository;
    this.otpContextHelp = otpContextHelp;
  }
}
