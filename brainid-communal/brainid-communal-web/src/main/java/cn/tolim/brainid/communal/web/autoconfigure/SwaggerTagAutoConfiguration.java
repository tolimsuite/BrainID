package cn.tolim.brainid.communal.web.autoconfigure;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import org.springdoc.core.customizers.GlobalOpenApiCustomizer;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;

@AutoConfiguration
@ConditionalOnProperty(name = "springdoc.api-docs.enabled", havingValue = "true")
public class SwaggerTagAutoConfiguration {

    @Bean
    GlobalOpenApiCustomizer chineseTagCustomizer() {
        return openApi -> {
            if (openApi.getPaths() == null) {
                return;
            }
            openApi.getPaths().values().forEach(pathItem ->
                    pathItem.readOperations().forEach(operation -> translateTags(operation)));
            if (openApi.getTags() != null) {
                openApi.getTags().forEach(tag -> tag.setName(SwaggerTagNames.translate(tag.getName())));
            }
        };
    }

    private void translateTags(Operation operation) {
        if (operation.getTags() == null) {
            return;
        }
        operation.setTags(operation.getTags().stream()
                .map(SwaggerTagNames::translate)
                .distinct()
                .toList());
    }
}
