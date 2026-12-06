package cn.tolim.brainid.communal.web.autoconfigure;

import cn.tolim.brainid.communal.core.api.ApiVersion;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.ExternalDocumentation;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springdoc.core.customizers.GlobalOpenApiCustomizer;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;

@AutoConfiguration
public class SwaggerAutoConfiguration {
    static final Logger _logger = LoggerFactory.getLogger(SwaggerAutoConfiguration.class);

    static final String OFFICIAL_WEBSITE = "https://www.tolim.cn/";

    @Value("${brainid.swagger.title}")
    String title;

    @Value("${brainid.swagger.description}")
    String description;

    @Value("${brainid.swagger.version}")
    String version;

    @Value("${springdoc.swagger-ui.enabled}")
    boolean enable;


    @Bean
    GroupedOpenApi userApi() {
        String[] paths = {
                ApiVersion.PREFIX + "/**"
        };
        String[] packagedToMatch = {"cn.tolim.brainid"};
        _logger.debug("swagger-ui enable {}", enable);
        if (enable) {
            return GroupedOpenApi.builder().group(title)
                    .pathsToMatch(paths)
                    .packagesToScan(packagedToMatch).build();
        } else {
            return null;
        }
    }

    @Bean
    GlobalOpenApiCustomizer securitySchemesCustomizer() {
        return openApi -> {
            if (openApi.getComponents() == null) {
                openApi.setComponents(new Components());
            }
            openApi.getComponents()
                    .addSecuritySchemes("bearerAuth", new SecurityScheme()
                            .type(SecurityScheme.Type.HTTP)
                            .scheme("bearer")
                            .bearerFormat("JWT"))
                    .addSecuritySchemes("patAuth", new SecurityScheme()
                            .type(SecurityScheme.Type.HTTP)
                            .scheme("bearer")
                            .bearerFormat("PAT"))
                    .addSecuritySchemes("basicAuth", new SecurityScheme()
                            .type(SecurityScheme.Type.HTTP)
                            .scheme("basic"));
        };
    }

    @Bean
    OpenAPI docOpenAPI() {
        if (enable) {
            return new OpenAPI()
                    .info(
                            new Info()
                                    .title(title)
                                    .description(description)
                                    .version(version)
                                    .termsOfService(OFFICIAL_WEBSITE)
                                    .license(
                                            new License()
                                                    .name("Apache License, Version 2.0")
                                                    .url("http://www.apache.org/licenses/LICENSE-2.0")
                                    )
                    ).
                    externalDocs(
                            new ExternalDocumentation()
                                    .description("tolim.cn contact support@tolim.cn")
                                    .url(OFFICIAL_WEBSITE)
                    );
        } else {
            return null;
        }
    }
}
