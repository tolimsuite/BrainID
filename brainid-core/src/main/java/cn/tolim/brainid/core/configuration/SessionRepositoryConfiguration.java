package cn.tolim.brainid.core.configuration;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.session.config.SessionRepositoryCustomizer;
import org.springframework.session.data.redis.RedisIndexedSessionRepository;
import org.springframework.session.data.redis.RedisSessionMapper;

@Configuration(proxyBeanMethods = false)
public class SessionRepositoryConfiguration {

  @Bean
  public SessionRepositoryCustomizer<RedisIndexedSessionRepository>
      discardUnreadableRedisSessions() {
    RedisSessionMapper delegate = new RedisSessionMapper();
    return repository ->
        repository.setRedisSessionMapper(
            (id, entries) -> {
              try {
                return delegate.apply(id, entries);
              } catch (IllegalStateException exception) {
                return null;
              }
            });
  }
}
