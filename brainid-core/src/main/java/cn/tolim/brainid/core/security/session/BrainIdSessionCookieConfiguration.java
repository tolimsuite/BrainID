package cn.tolim.brainid.core.security.session;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.session.web.http.CookieSerializer;
import org.springframework.util.StringUtils;

@Configuration(proxyBeanMethods = false)
public class BrainIdSessionCookieConfiguration {

  @Bean
  @ConditionalOnMissingBean(CookieSerializer.class)
  public CookieSerializer brainIdSessionCookieSerializer(
      @Value("${brainid.session.cookie-slot:}") String applicationId,
      @Value("${server.servlet.session.cookie.name:}") String cookieName,
      @Value("${server.servlet.session.cookie.domain:}") String domain,
      @Value("${server.servlet.session.cookie.same-site:lax}") String sameSite,
      @Value("${server.servlet.session.cookie.secure:true}") boolean secure,
      @Value("${server.servlet.session.cookie.http-only:true}") boolean httpOnly) {
    if (!StringUtils.hasText(applicationId)) {
      throw new IllegalStateException("brainid.session.cookie-slot must be configured");
    }
    return new BrainIdSessionCookieSerializer(
        applicationId, cookieName, domain, sameSite, secure, httpOnly);
  }
}
