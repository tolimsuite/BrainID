package cn.tolim.brainid.portal.configuration;

import cn.tolim.brainid.core.security.session.ClusterSessionRegistryImpl;
import cn.tolim.brainid.core.security.session.SsoSessionManager;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.session.data.redis.autoconfigure.SessionDataRedisProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.session.SessionRegistryImpl;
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

  @Bean
  public SsoSessionManager ssoSessionManager(
      FindByIndexNameSessionRepository<? extends Session> sessionRepository,
      RedisSerializer<Object> serializer,
      @Value("${brainid.auth.session-namespace}") String authSessionNamespace) {
    if (!(sessionRepository instanceof RedisIndexedSessionRepository redisSessionRepository)) {
      return new SsoSessionManager(new SessionRegistryImpl());
    }
    RedisIndexedSessionRepository authSessionRepository =
        new RedisIndexedSessionRepository(redisSessionRepository.getSessionRedisOperations());
    authSessionRepository.setDefaultSerializer(serializer);
    authSessionRepository.setRedisKeyNamespace(authSessionNamespace);
    return new SsoSessionManager(
        new ClusterSessionRegistryImpl<>(authSessionRepository, authSessionNamespace));
  }
}
