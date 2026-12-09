package cn.tolim.brainid.protocol.oidc;

import io.swagger.v3.oas.models.OpenAPI;
import org.jspecify.annotations.NonNull;
import org.springdoc.core.customizers.GlobalOpenApiCustomizer;
import org.springframework.beans.BeansException;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;

public class OidcOpenApiCustomizer implements GlobalOpenApiCustomizer, ApplicationContextAware {

  private ApplicationContext applicationContext;

  @Override
  public void customise(OpenAPI openApi) {}

  @Override
  public void setApplicationContext(@NonNull ApplicationContext applicationContext)
      throws BeansException {
    this.applicationContext = applicationContext;
  }
}
