package cn.tolim.brainid.core.configuration;

import static cn.tolim.brainid.support.constant.BrainIdConstants.CONTEXT_ENDPOINT;
import static cn.tolim.brainid.support.constant.BrainIdConstants.CONTEXT_ENDPOINT_GROUP_NAME;

import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ApiConfiguration {

  @Bean
  public GroupedOpenApi contextRestApi() {
    return GroupedOpenApi.builder()
        .group(CONTEXT_ENDPOINT_GROUP_NAME)
        .pathsToMatch(CONTEXT_ENDPOINT + "/**")
        .build();
  }
}
