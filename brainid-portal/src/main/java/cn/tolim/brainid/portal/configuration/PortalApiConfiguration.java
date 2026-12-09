package cn.tolim.brainid.portal.configuration;

import cn.tolim.brainid.support.Version;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Paths;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

@Configuration
public class PortalApiConfiguration {

  private Info info() {
    Contact contact = new Contact();
    contact.setEmail("support@tolim.cn");
    contact.setName("BrainID");
    contact.setUrl("https://brainid.tolim.cn");
    return new Info()
        .title(environment.getProperty("spring.application.name"))
        .description("BrainID portal REST API documentation")
        .termsOfService("https://brainid.tolim.cn")
        .contact(contact)
        .version(Version.VERSION);
  }

  @Bean
  public OpenAPI openApi() {
    OpenAPI openApi = new OpenAPI();
    openApi.setComponents(new Components());
    openApi.setPaths(new Paths());
    openApi.setInfo(info());
    return openApi;
  }

  private final Environment environment;

  public PortalApiConfiguration(Environment environment) {
    this.environment = environment;
  }
}
