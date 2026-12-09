package cn.tolim.brainid.authentication.mail.configurer;

import static cn.tolim.brainid.support.security.util.HttpSecurityFilterOrderRegistrationUtils.putFilterAfter;

import cn.tolim.brainid.authentication.mail.filter.MailOtpAuthenticationFilter;
import cn.tolim.brainid.authentication.mail.filter.SendMailOtpFilter;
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

public class MailOtpAuthenticationConfigurer
    extends AbstractAuthenticationFilterConfigurer<
        HttpSecurity, MailOtpAuthenticationConfigurer, MailOtpAuthenticationFilter> {

  @Setter @NonNull
  private String loginProcessingUrl = MailOtpAuthenticationFilter.DEFAULT_FILTER_PROCESSES_URI;

  @Override
  public void init(HttpSecurity http) {

    http.addFilterBefore(
        new SendMailOtpFilter(userRepository, otpContextHelp),
        OAuth2LoginAuthenticationFilter.class);

    this.setAuthenticationFilter(
        new MailOtpAuthenticationFilter(userDetailsService, otpContextHelp));
    putFilterAfter(http, this.getAuthenticationFilter(), SendMailOtpFilter.class);

    super.loginProcessingUrl(this.loginProcessingUrl);
    super.init(http);
  }

  public RequestMatcher getRequestMatcher() {
    return MailOtpAuthenticationFilter.getRequestMatcher();
  }

  private final UserRepository userRepository;
  private final UserDetailsService userDetailsService;

  private final OtpContextHelp otpContextHelp;

  public MailOtpAuthenticationConfigurer(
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

  public static MailOtpAuthenticationConfigurer mailOtp(
      UserRepository userRepository,
      UserDetailsService userDetailsService,
      OtpContextHelp otpContextHelp) {
    return new MailOtpAuthenticationConfigurer(userRepository, userDetailsService, otpContextHelp);
  }
}
