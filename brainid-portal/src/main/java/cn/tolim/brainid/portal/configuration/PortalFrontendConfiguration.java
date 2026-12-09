package cn.tolim.brainid.portal.configuration;

import java.io.IOException;
import org.jspecify.annotations.NonNull;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

@Configuration
public class PortalFrontendConfiguration implements WebMvcConfigurer {

  @Override
  public void addResourceHandlers(ResourceHandlerRegistry registry) {

    registry
        .addResourceHandler("/**")
        .addResourceLocations("classpath:/fe/")
        .resourceChain(true)
        .addResolver(
            new PathResourceResolver() {

              @Override
              protected Resource getResource(
                  @NonNull String resourcePath, @NonNull Resource location) throws IOException {
                Resource resource = super.getResource(resourcePath, location);
                if (resource == null) {
                  resource = super.getResource("index.html", location);
                }
                return resource;
              }
            });
  }
}
