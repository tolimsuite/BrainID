package cn.tolim.brainid.protocol.form;

import cn.tolim.brainid.application.core.ApplicationServiceLoader;
import cn.tolim.brainid.protocol.form.jackson.FormAuthorizationModule;
import lombok.Setter;
import org.springframework.beans.factory.config.AutowireCapableBeanFactory;
import org.springframework.data.redis.core.RedisOperations;
import org.springframework.security.jackson.SecurityJacksonModules;
import org.springframework.util.Assert;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

public class RedisFormAuthorizationService extends AbstractFormAuthorizationService {

  public RedisFormAuthorizationService(
      RedisOperations<String, String> redisOperations,
      AutowireCapableBeanFactory beanFactory,
      ApplicationServiceLoader applicationServiceLoader) {
    super(applicationServiceLoader);
    Assert.notNull(redisOperations, "redisOperations mut not be null");
    this.redisOperations = redisOperations;
    ClassLoader classLoader = RedisFormAuthorizationService.class.getClassLoader();
    objectMapper =
        JsonMapper.builder()
            .addModules(SecurityJacksonModules.getModules(classLoader))
            .addModule(new FormAuthorizationModule())
            .build();
  }

  private final RedisOperations<String, String> redisOperations;

  @Setter private ObjectMapper objectMapper;
}
