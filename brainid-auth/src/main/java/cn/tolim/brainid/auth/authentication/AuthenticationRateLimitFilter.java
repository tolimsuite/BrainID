package cn.tolim.brainid.auth.authentication;

import static cn.tolim.brainid.auth.constant.AuthConstants.ACCOUNT_PATH;
import static cn.tolim.brainid.auth.constant.AuthConstants.FORGET_PASSWORD;
import static cn.tolim.brainid.auth.constant.AuthConstants.FORGET_PASSWORD_CODE;
import static cn.tolim.brainid.auth.constant.AuthConstants.PREPARE_FORGET_PASSWORD;
import static cn.tolim.brainid.auth.constant.AuthConstants.RESET_PASSWORD;
import static cn.tolim.brainid.authentication.core.filter.IdentityProviderBindUserAuthenticationFilter.DEFAULT_FILTER_PROCESSES_URI;
import static cn.tolim.brainid.authentication.mail.filter.SendMailOtpFilter.LOGIN_MAIL_SEND;
import static cn.tolim.brainid.authentication.sms.filter.SendSmsOtpFilter.LOGIN_SMS_SEND;
import static cn.tolim.brainid.communal.constant.ProtocolConstants.OidcEndpointConstants.TOKEN_ENDPOINT;
import static cn.tolim.brainid.support.constant.BrainIdConstants.COLON;
import static cn.tolim.brainid.support.security.constant.SecurityConstants.FORM_LOGIN;
import static cn.tolim.brainid.support.security.constant.SecurityConstants.LOGIN_PATH;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpMethod.PUT;

import cn.tolim.brainid.support.autoconfiguration.SupportProperties;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.result.ApiRestResult;
import cn.tolim.brainid.support.security.web.ClientIpResolver;
import cn.tolim.brainid.support.util.HttpResponseUtils;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import java.util.List;
import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.cache.autoconfigure.CacheProperties;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.http.HttpStatus;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.AndRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

public class AuthenticationRateLimitFilter extends OncePerRequestFilter {

  private static final Logger logger =
      LoggerFactory.getLogger(AuthenticationRateLimitFilter.class);

  private static final Duration WINDOW = Duration.ofMinutes(1);

  private static final DefaultRedisScript<Long> INCREMENT =
      new DefaultRedisScript<>(
          "local count = redis.call('INCR', KEYS[1]) "
              + "if count == 1 then redis.call('EXPIRE', KEYS[1], ARGV[1]) end "
              + "return count",
          Long.class);

  private static final RequestMatcher PASSWORD_GRANT_TOKEN =
      new AndRequestMatcher(
          PathPatternRequestMatcher.pathPattern(POST, TOKEN_ENDPOINT),
          request -> "password".equals(request.getParameter("grant_type")));

  private static final List<RequestMatcher> LOGIN =
      List.of(
          PathPatternRequestMatcher.pathPattern(POST, FORM_LOGIN),
          PathPatternRequestMatcher.pathPattern(PUT, ACCOUNT_PATH + RESET_PASSWORD),
          PathPatternRequestMatcher.pathPattern(POST, DEFAULT_FILTER_PROCESSES_URI),
          PASSWORD_GRANT_TOKEN);

  private static final List<RequestMatcher> OTP_SEND =
      List.of(
          PathPatternRequestMatcher.pathPattern(POST, LOGIN_SMS_SEND),
          PathPatternRequestMatcher.pathPattern(POST, LOGIN_MAIL_SEND),
          PathPatternRequestMatcher.pathPattern(POST, LOGIN_PATH + "/mfa/send"),
          PathPatternRequestMatcher.pathPattern(GET, ACCOUNT_PATH + FORGET_PASSWORD_CODE));

  private static final List<RequestMatcher> OTP_VERIFY =
      List.of(
          PathPatternRequestMatcher.pathPattern(POST, LOGIN_PATH + "/otp/**"),
          PathPatternRequestMatcher.pathPattern(POST, LOGIN_PATH + "/mfa/verify"),
          PathPatternRequestMatcher.pathPattern(POST, ACCOUNT_PATH + PREPARE_FORGET_PASSWORD),
          PathPatternRequestMatcher.pathPattern(PUT, ACCOUNT_PATH + FORGET_PASSWORD));

  private final StringRedisTemplate redisTemplate;

  private final String keyPrefix;

  private final int loginLimit;

  private final int otpSendLimit;

  private final int otpVerifyLimit;

  private final ClientIpResolver clientIpResolver;

  public AuthenticationRateLimitFilter(
      StringRedisTemplate redisTemplate,
      CacheProperties cacheProperties,
      SupportProperties supportProperties,
      ClientIpResolver clientIpResolver) {
    this.redisTemplate = redisTemplate;
    this.keyPrefix = cacheProperties.getRedis().getKeyPrefix();
    this.loginLimit = supportProperties.getSecurity().getRateLimitLogin();
    this.otpSendLimit = supportProperties.getSecurity().getRateLimitOtpSend();
    this.otpVerifyLimit = supportProperties.getSecurity().getRateLimitOtpVerify();
    this.clientIpResolver = clientIpResolver;
  }

  @Override
  protected void doFilterInternal(
      @NonNull HttpServletRequest request,
      @NonNull HttpServletResponse response,
      @NonNull FilterChain filterChain)
      throws ServletException, IOException {
    Bucket bucket = resolveBucket(request);
    if (bucket == null) {
      filterChain.doFilter(request, response);
      return;
    }
    String ip = clientIpResolver.resolve(request);
    String key =
        keyPrefix + COLON + "rate_limit" + COLON + bucket.name().toLowerCase() + COLON + ip;
    Long count =
        redisTemplate.execute(INCREMENT, List.of(key), String.valueOf(WINDOW.getSeconds()));
    if (count != null && count > limit(bucket)) {
      logger.info(Messages.get("log.auth.rate_limit.exceeded", bucket.name(), ip));
      HttpResponseUtils.flushResponseJson(
          response,
          HttpStatus.TOO_MANY_REQUESTS.value(),
          ApiRestResult.err().message(Messages.get("error.auth.rate_limit.exceeded")));
      return;
    }
    filterChain.doFilter(request, response);
  }

  private int limit(Bucket bucket) {
    return switch (bucket) {
      case LOGIN -> loginLimit;
      case OTP_SEND -> otpSendLimit;
      case OTP_VERIFY -> otpVerifyLimit;
    };
  }

  private Bucket resolveBucket(HttpServletRequest request) {
    if (LOGIN.stream().anyMatch(matcher -> matcher.matches(request))) {
      return Bucket.LOGIN;
    }
    if (OTP_SEND.stream().anyMatch(matcher -> matcher.matches(request))) {
      return Bucket.OTP_SEND;
    }
    if (OTP_VERIFY.stream().anyMatch(matcher -> matcher.matches(request))) {
      return Bucket.OTP_VERIFY;
    }
    return null;
  }

  private enum Bucket {
    LOGIN,
    OTP_SEND,
    OTP_VERIFY
  }
}
