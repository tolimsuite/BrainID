package cn.tolim.brainid.openapi.configuration;

import static cn.tolim.brainid.openapi.constant.OpenApiV1Constants.OPEN_API_NAME;
import static cn.tolim.brainid.openapi.constant.OpenApiV1Constants.OPEN_API_V1_PATH;

import cn.tolim.brainid.support.Version;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

@Configuration
public class OpenApiConfiguration {

  @Bean
  public GroupedOpenApi permissionRestApi() {
    return GroupedOpenApi.builder()
        .group(OPEN_API_NAME)
        .pathsToMatch(OPEN_API_V1_PATH + "/**")
        .build();
  }

  private Info info() {
    Contact contact = new Contact();
    contact.setEmail("support@tolim.cn");
    contact.setName("BrainID");
    contact.setUrl("https://brainid.tolim.cn");
    return new Info()
        .title(environment.getProperty("spring.application.name"))
        .description("REST API documentation")
        .termsOfService("https://brainid.tolim.cn")
        .contact(contact)
        .version(Version.VERSION);
  }

  @Bean
  public OpenAPI openApi() {
    return new OpenAPI().info(info());
  }

  private final Environment environment;

  public OpenApiConfiguration(Environment environment) {
    this.environment = environment;
  }
}
