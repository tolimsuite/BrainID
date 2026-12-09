package cn.tolim.brainid.authentication.sms.configurer;

import static cn.tolim.brainid.support.security.util.HttpSecurityFilterOrderRegistrationUtils.putFilterAfter;

import cn.tolim.brainid.authentication.sms.filter.SendSmsOtpFilter;
import cn.tolim.brainid.authentication.sms.filter.SmsOtpAuthenticationFilter;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.core.security.otp.OtpContextHelp;
import lombok.NonNull;
import lombok.Setter;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractAuthenticationFilterConfigurer;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.oauth2.client.web.OAuth2LoginAuthenticationFilter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.util.Assert;

public class SmsOtpAuthenticationConfigurer
    extends AbstractAuthenticationFilterConfigurer<
        HttpSecurity, SmsOtpAuthenticationConfigurer, SmsOtpAuthenticationFilter> {
  @Setter @NonNull
  private String loginProcessingUrl = SmsOtpAuthenticationFilter.DEFAULT_FILTER_PROCESSES_URI;

  @Override
  public void init(HttpSecurity http) {
    http.addFilterBefore(
        new SendSmsOtpFilter(userRepository, otpContextHelp),
        OAuth2LoginAuthenticationFilter.class);

    this.setAuthenticationFilter(
        new SmsOtpAuthenticationFilter(userDetailsService, otpContextHelp));
    putFilterAfter(http, this.getAuthenticationFilter(), SendSmsOtpFilter.class);

    super.loginProcessingUrl(this.loginProcessingUrl);
    super.init(http);
  }

  public RequestMatcher getRequestMatcher() {
    return SendSmsOtpFilter.getRequestMatcher();
  }

  private final UserRepository userRepository;
  private final UserDetailsService userDetailsService;

  private final OtpContextHelp otpContextHelp;

  public SmsOtpAuthenticationConfigurer(
      UserRepository userRepository,
      UserDetailsService userDetailsService,
      OtpContextHelp otpContextHelp) {
    Assert.notNull(userRepository, "userRepository must not be null");
    Assert.notNull(userDetailsService, "userDetailsService must not be null");
    Assert.notNull(otpContextHelp, "otpContextHelp must not be null");
    this.userDetailsService = userDetailsService;
    this.userRepository = userRepository;
    this.otpContextHelp = otpContextHelp;
  }

  @Override
  protected RequestMatcher createLoginProcessingUrlMatcher(String loginProcessingUrl) {
    return PathPatternRequestMatcher.pathPattern(HttpMethod.POST, loginProcessingUrl);
  }

  public static SmsOtpAuthenticationConfigurer smsOtp(
      UserRepository userRepository,
      UserDetailsService userDetailsService,
      OtpContextHelp otpContextHelp) {
    return new SmsOtpAuthenticationConfigurer(userRepository, userDetailsService, otpContextHelp);
  }
}
