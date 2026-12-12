package cn.tolim.brainid.openapi.configuration;

import static cn.tolim.brainid.openapi.constant.OpenApiV1Constants.ACCESS_TOKEN_PATH;
import static cn.tolim.brainid.openapi.constant.OpenApiV1Constants.OPEN_API_NAME;
import static cn.tolim.brainid.openapi.constant.OpenApiV1Constants.OPEN_API_V1_PATH;

import cn.tolim.brainid.openapi.authorization.AccessTokenAuthenticationFilter;
import cn.tolim.brainid.support.Version;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.GlobalOpenApiCustomizer;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

@Configuration
public class OpenApiConfiguration {

  static final String ACCESS_TOKEN_SECURITY_SCHEME = "accessToken";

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
    SecurityScheme accessToken =
        new SecurityScheme()
            .type(SecurityScheme.Type.APIKEY)
            .in(SecurityScheme.In.HEADER)
            .name(AccessTokenAuthenticationFilter.ACCESS_TOKEN_HEADER)
            .description("Access token issued by " + ACCESS_TOKEN_PATH);
    return new OpenAPI()
        .info(info())
        .components(new Components().addSecuritySchemes(ACCESS_TOKEN_SECURITY_SCHEME, accessToken));
  }

  @Bean
  public GlobalOpenApiCustomizer accessTokenSecurityCustomizer() {
    return openApi ->
        openApi
            .getPaths()
            .forEach(
                (path, pathItem) -> {
                  if (ACCESS_TOKEN_PATH.equals(path)) {
                    return;
                  }
                  pathItem
                      .readOperations()
                      .forEach(
                          operation ->
                              operation.addSecurityItem(
                                  new SecurityRequirement().addList(ACCESS_TOKEN_SECURITY_SCHEME)));
                });
  }

  private final Environment environment;

  public OpenApiConfiguration(Environment environment) {
    this.environment = environment;
  }
}
