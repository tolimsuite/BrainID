package cn.tolim.brainid.mgt.configuration;

import cn.tolim.brainid.core.web.frontend.FrontendCacheFilter;
import cn.tolim.brainid.core.web.frontend.FrontendResourceResolver;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class MgtFrontendConfiguration implements WebMvcConfigurer {

  @Override
  public void addResourceHandlers(ResourceHandlerRegistry registry) {

    registry
        .addResourceHandler("/**")
        .addResourceLocations("classpath:/fe/")
        .resourceChain(true)
        .addResolver(new FrontendResourceResolver());
  }

  @Bean
  public FrontendCacheFilter frontendCacheFilter() {
    return new FrontendCacheFilter();
  }
}
