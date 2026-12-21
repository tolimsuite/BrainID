package cn.tolim.brainid.auth.configuration;

import cn.tolim.brainid.core.security.session.ClusterSessionRegistryImpl;
import cn.tolim.brainid.core.security.session.SsoSessionManager;
import org.springframework.boot.session.data.redis.autoconfigure.SessionDataRedisProperties;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.Session;
import org.springframework.session.config.SessionRepositoryCustomizer;
import org.springframework.session.data.redis.RedisIndexedSessionRepository;

@Configuration
public class AuthSessionConfiguration {

  @Bean
  public SessionRepositoryCustomizer<RedisIndexedSessionRepository> sessionRepositoryCustomizer(
      RedisSerializer<Object> serializer, ApplicationEventPublisher applicationEventPublisher) {
    return repository -> {
      repository.setDefaultSerializer(serializer);
      repository.setApplicationEventPublisher(applicationEventPublisher);
    };
  }

  @Bean
  public SessionRegistry sessionRegistry(
      FindByIndexNameSessionRepository<? extends Session> sessionRepository,
      SessionDataRedisProperties sessionDataRedisProperties) {
    return new ClusterSessionRegistryImpl<>(
        sessionRepository, sessionDataRedisProperties.getNamespace());
  }

  @Bean
  public SsoSessionManager ssoSessionManager(SessionRegistry sessionRegistry) {
    return new SsoSessionManager(sessionRegistry);
  }
}
