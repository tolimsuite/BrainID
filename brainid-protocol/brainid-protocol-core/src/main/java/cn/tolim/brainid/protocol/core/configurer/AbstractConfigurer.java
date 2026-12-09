package cn.tolim.brainid.protocol.core.configurer;

import cn.tolim.brainid.protocol.core.EndpointMatcher;
import org.springframework.security.config.ObjectPostProcessor;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;

public abstract class AbstractConfigurer {
  private final ObjectPostProcessor<Object> objectPostProcessor;

  public AbstractConfigurer(ObjectPostProcessor<Object> objectPostProcessor) {
    this.objectPostProcessor = objectPostProcessor;
  }

  public abstract void init(HttpSecurity httpSecurity);

  public abstract void configure(HttpSecurity httpSecurity);

  public abstract EndpointMatcher getEndpointMatcher();

  public final <T> T postProcess(T object) {
    return (T) this.objectPostProcessor.postProcess(object);
  }

  public final ObjectPostProcessor<Object> getObjectPostProcessor() {
    return this.objectPostProcessor;
  }
}
