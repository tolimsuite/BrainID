package cn.tolim.brainid.protocol.cas;

import io.swagger.v3.oas.models.OpenAPI;
import org.springdoc.core.customizers.GlobalOpenApiCustomizer;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;

public class CasOpenApiCustomizer implements GlobalOpenApiCustomizer, ApplicationContextAware {

  @Override
  public void customise(OpenAPI openApi) {}

  @Override
  public void setApplicationContext(ApplicationContext applicationContext) {}
}
