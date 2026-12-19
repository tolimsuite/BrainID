package cn.tolim.brainid.authentication.mail.filter;

import static cn.tolim.brainid.authentication.mail.constant.MailOtpAuthenticationConstants.OTP_LOGIN;
import static cn.tolim.brainid.support.exception.enums.ExceptionStatus.EX000102;

import cn.tolim.brainid.authentication.core.IdentityProviderType;
import cn.tolim.brainid.authentication.core.authentication.AccountStatusChecker;
import cn.tolim.brainid.authentication.core.authentication.OtpAuthentication;
import cn.tolim.brainid.authentication.mail.constant.MailOtpAuthenticationConstants;
import cn.tolim.brainid.authentication.mail.exception.CaptchaNotExistException;
import cn.tolim.brainid.authentication.mail.exception.MailNotExistException;
import cn.tolim.brainid.communal.enums.MailType;
import cn.tolim.brainid.communal.enums.MessageNoticeChannel;
import cn.tolim.brainid.core.security.otp.OtpContextHelp;
import cn.tolim.brainid.support.exception.InfoValidityFailException;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.result.ApiRestResult;
import cn.tolim.brainid.support.util.HttpResponseUtils;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Objects;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.authentication.AbstractAuthenticationProcessingFilter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.util.Assert;

public class MailOtpAuthenticationFilter extends AbstractAuthenticationProcessingFilter {

  private final Logger logger = LoggerFactory.getLogger(MailOtpAuthenticationFilter.class);

  public static final String METHOD = "POST";

  private String recipientParameter = MailOtpAuthenticationConstants.RECIPIENT_KEY;
  private String codeParameter = MailOtpAuthenticationConstants.CODE_KEY;

  public static final String DEFAULT_FILTER_PROCESSES_URI = OTP_LOGIN + "/mail";

  public static final RequestMatcher MAIL_LOGIN_MATCHER =
      PathPatternRequestMatcher.pathPattern(HttpMethod.POST, DEFAULT_FILTER_PROCESSES_URI);

  private boolean postOnly = true;

  @Override
  public Authentication attemptAuthentication(
      HttpServletRequest request, HttpServletResponse response) throws AuthenticationException {
    try {
      if (postOnly && !METHOD.equalsIgnoreCase(request.getMethod())) {
        throw new AuthenticationServiceException(
            Messages.get("error.authentication.filter.method_not_supported", request.getMethod()));
      }

      String recipient = Objects.toString(obtainUsername(request), "").trim();
      if (StringUtils.isBlank(recipient)) {
        throw new MailNotExistException();
      }
      String code = Objects.toString(obtainCode(request), "").trim();
      if (StringUtils.isBlank(code)) {
        throw new CaptchaNotExistException();
      }
      UserDetails userDetails = userDetailsService.loadUserByUsername(recipient);
      AccountStatusChecker.check(userDetails);
      IdentityProviderType type = checkOtp(recipient, code);
      OtpAuthentication authentication =
          new OtpAuthentication(userDetails, recipient, type.value(), userDetails.getAuthorities());

      setDetails(request, authentication);
      return authentication;
    } catch (Exception e) {
      HttpResponseUtils.flushResponseJson(
          response,
          HttpStatus.BAD_REQUEST.value(),
          ApiRestResult.builder()
              .status(EX000102.getCode())
              .message(EX000102.getMessage())
              .build());
      return null;
    }
  }

  public IdentityProviderType checkOtp(String recipient, String code) {
    Boolean checkOtp =
        otpContextHelp.checkOtp(
            MailType.LOGIN.getCode(), MessageNoticeChannel.MAIL, recipient, code);
    if (!checkOtp) {
      logger.warn(Messages.get("log.authentication.mail.otp_failed"));
      throw new InfoValidityFailException(EX000102.getMessage());
    }
    return IdentityProviderType.MAIL;
  }

  public String getFilterProcessesUri() {
    return DEFAULT_FILTER_PROCESSES_URI;
  }

  protected String obtainUsername(HttpServletRequest request) {
    return request.getParameter(recipientParameter);
  }

  protected String obtainCode(HttpServletRequest request) {
    return request.getParameter(codeParameter);
  }

  protected void setDetails(HttpServletRequest request, OtpAuthentication authRequest) {
    authRequest.setDetails(authenticationDetailsSource.buildDetails(request));
  }

  public void setPostOnly(boolean postOnly) {
    this.postOnly = postOnly;
  }

  public final String getRecipientParameter() {
    return recipientParameter;
  }

  public final String getCodeParameter() {
    return codeParameter;
  }

  public void setRecipientParameter(String recipientParameter) {
    Assert.hasText(recipientParameter, "Recipient parameter must not be empty or null");
    this.recipientParameter = recipientParameter;
  }

  public void setCodeParameter(String codeParameter) {
    Assert.hasText(codeParameter, "Code parameter must not be empty or null");
    this.codeParameter = codeParameter;
  }

  public static RequestMatcher getRequestMatcher() {
    return MAIL_LOGIN_MATCHER;
  }

  private final OtpContextHelp otpContextHelp;

  private final UserDetailsService userDetailsService;

  public MailOtpAuthenticationFilter(
      UserDetailsService userDetailsService, OtpContextHelp otpContextHelp) {
    super(MAIL_LOGIN_MATCHER);
    this.userDetailsService = userDetailsService;
    this.otpContextHelp = otpContextHelp;
  }
}
