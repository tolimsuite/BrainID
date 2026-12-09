package cn.tolim.brainid.portal.configuration;

import cn.tolim.brainid.core.security.session.ClusterSessionRegistryImpl;
import org.springframework.boot.session.data.redis.autoconfigure.SessionDataRedisProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.Session;
import org.springframework.session.config.SessionRepositoryCustomizer;
import org.springframework.session.data.redis.RedisIndexedSessionRepository;

@Configuration
public class PortalSessionConfiguration {

  @Bean
  public SessionRepositoryCustomizer<RedisIndexedSessionRepository> sessionRepositoryCustomizer(
      RedisSerializer<Object> serializer) {
    return repository -> repository.setDefaultSerializer(serializer);
  }

  @Bean
  public SessionRegistry sessionRegistry(
      FindByIndexNameSessionRepository<? extends Session> sessionRepository,
      SessionDataRedisProperties sessionDataRedisProperties) {
    return new ClusterSessionRegistryImpl<>(
        sessionRepository, sessionDataRedisProperties.getNamespace());
  }
}
