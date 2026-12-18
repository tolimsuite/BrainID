package cn.tolim.brainid.auth.authentication;

import static cn.tolim.brainid.auth.constant.AuthConstants.ACCOUNT_PATH;
import static cn.tolim.brainid.auth.constant.AuthConstants.PREPARE_FORGET_PASSWORD;
import static cn.tolim.brainid.authentication.sms.filter.SendSmsOtpFilter.LOGIN_SMS_SEND;
import static cn.tolim.brainid.support.i18n.Messages.get;
import static cn.tolim.brainid.support.security.constant.SecurityConstants.FORM_LOGIN;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import jakarta.servlet.FilterChain;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import cn.tolim.brainid.support.autoconfiguration.SupportProperties;
import org.springframework.boot.cache.autoconfigure.CacheProperties;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class AuthenticationRateLimitFilterTest {

  private static final String IP = "10.0.0.1";

  private final StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
  private final CacheProperties cacheProperties = cacheProperties();
  private final SupportProperties supportProperties = new SupportProperties();
  private final AuthenticationRateLimitFilter filter =
      new AuthenticationRateLimitFilter(redisTemplate, cacheProperties, supportProperties);
  private final FilterChain chain = mock(FilterChain.class);

  @SuppressWarnings("unchecked")
  private void stubCount(long count) {
    when(redisTemplate.execute(any(RedisScript.class), anyList(), any())).thenReturn(count);
  }

  @Test
  void allowsRequestsBelowTheLimit() throws Exception {
    stubCount(3);
    MockHttpServletResponse response = new MockHttpServletResponse();

    filter.doFilter(loginRequest(), response, chain);

    verify(chain).doFilter(any(), any());
  }

  @Test
  void rejectsRequestsAboveTheOtpSendLimit() throws Exception {
    stubCount(6);
    MockHttpServletResponse response = new MockHttpServletResponse();

    filter.doFilter(otpSendRequest(), response, chain);

    assertThat(response.getStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS.value());
    assertThat(response.getContentAsString()).contains(get("error.auth.rate_limit.exceeded"));
    verifyNoInteractions(chain);
  }

  @Test
  void rejectsRequestsAboveTheLoginLimit() throws Exception {
    stubCount(21);
    MockHttpServletResponse response = new MockHttpServletResponse();

    filter.doFilter(loginRequest(), response, chain);

    assertThat(response.getStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS.value());
    verifyNoInteractions(chain);
  }

  @Test
  void ignoresRequestsOutsideTheAuthenticationEndpoints() throws Exception {
    MockHttpServletResponse response = new MockHttpServletResponse();
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/apis/brainid.tolim.cn");
    request.setRemoteAddr(IP);

    filter.doFilter(request, response, chain);

    verify(chain).doFilter(any(), any());
    verifyNoInteractions(redisTemplate);
  }

  @Test
  void honorsConfiguredLimits() throws Exception {
    supportProperties.getSecurity().setRateLimitLogin(1);
    stubCount(2);
    MockHttpServletResponse response = new MockHttpServletResponse();
    AuthenticationRateLimitFilter configured =
        new AuthenticationRateLimitFilter(redisTemplate, cacheProperties, supportProperties);

    configured.doFilter(loginRequest(), response, chain);

    assertThat(response.getStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS.value());
    verifyNoInteractions(chain);
  }

  @Test
  void buildsTheCounterKeyFromPrefixBucketAndIp() throws Exception {
    stubCount(1);
    MockHttpServletResponse response = new MockHttpServletResponse();

    filter.doFilter(loginRequest(), response, chain);

    ArgumentCaptor<List<String>> keys = ArgumentCaptor.forClass(List.class);
    verify(redisTemplate).execute(any(RedisScript.class), keys.capture(), any());
    assertThat(keys.getValue()).containsExactly("brainid:rate_limit:login:" + IP);
  }

  @Test
  void buildsTheCounterKeyFromTheForwardedClientIp() throws Exception {
    stubCount(1);
    MockHttpServletRequest request = loginRequest();
    request.setRemoteAddr("172.18.0.1");
    request.addHeader("X-Forwarded-For", "203.0.113.10, 172.18.0.1");
    MockHttpServletResponse response = new MockHttpServletResponse();

    filter.doFilter(request, response, chain);

    ArgumentCaptor<List<String>> keys = ArgumentCaptor.forClass(List.class);
    verify(redisTemplate).execute(any(RedisScript.class), keys.capture(), any());
    assertThat(keys.getValue()).containsExactly("brainid:rate_limit:login:203.0.113.10");
  }

  private MockHttpServletRequest loginRequest() {
    MockHttpServletRequest request = new MockHttpServletRequest("POST", FORM_LOGIN);
    request.setRemoteAddr(IP);
    return request;
  }

  private MockHttpServletRequest otpSendRequest() {
    MockHttpServletRequest request = new MockHttpServletRequest("POST", LOGIN_SMS_SEND);
    request.setRemoteAddr(IP);
    return request;
  }

  private static CacheProperties cacheProperties() {
    CacheProperties properties = new CacheProperties();
    properties.getRedis().setKeyPrefix("brainid");
    return properties;
  }
}
