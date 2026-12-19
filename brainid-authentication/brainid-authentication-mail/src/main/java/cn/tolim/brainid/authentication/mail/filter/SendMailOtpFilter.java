package cn.tolim.brainid.authentication.mail.filter;

import static cn.tolim.brainid.communal.enums.MessageNoticeChannel.MAIL;
import static cn.tolim.brainid.support.security.constant.SecurityConstants.LOGIN_PATH;

import cn.tolim.brainid.authentication.mail.constant.MailOtpAuthenticationConstants;
import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.enums.MailType;
import cn.tolim.brainid.communal.exception.OtpSendTooFrequentlyException;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.core.security.otp.OtpContextHelp;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.result.ApiRestResult;
import cn.tolim.brainid.support.util.HttpResponseUtils;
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

public class SendMailOtpFilter extends OncePerRequestFilter {

  private static final Logger logger = LoggerFactory.getLogger(SendMailOtpFilter.class);

  public static final String LOGIN_MAIL_SEND = LOGIN_PATH + "/mail/send";

  public static final RequestMatcher MAIL_SEND_OPT_MATCHER =
      PathPatternRequestMatcher.pathPattern(HttpMethod.POST, LOGIN_MAIL_SEND);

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
    String recipient = request.getParameter(MailOtpAuthenticationConstants.RECIPIENT_KEY);
    if (StringUtils.isNotBlank(recipient)) {
      sendOtp(recipient);
    }
    HttpResponseUtils.flushResponseJson(response, HttpStatus.OK.value(), ApiRestResult.ok());
  }

  public RequestMatcher getRequestMatcher() {
    return MAIL_SEND_OPT_MATCHER;
  }

  public boolean sendOtp(String recipient) {
    Optional<UserEntity> user = userRepository.findByEmail(recipient);
    if (user.isPresent()) {
      try {
        otpContextHelp.sendOtp(recipient, MailType.LOGIN.getCode(), MAIL);
      } catch (OtpSendTooFrequentlyException e) {
        logger.debug(Messages.get("error.core.otp.send_too_frequently"));
      }
      return true;
    }
    return false;
  }

  private final UserRepository userRepository;
  private final OtpContextHelp otpContextHelp;

  public SendMailOtpFilter(UserRepository userRepository, OtpContextHelp otpContextHelp) {
    this.userRepository = userRepository;
    this.otpContextHelp = otpContextHelp;
  }
}
