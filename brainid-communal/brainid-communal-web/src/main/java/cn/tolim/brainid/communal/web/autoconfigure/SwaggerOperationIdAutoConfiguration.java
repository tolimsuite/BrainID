package cn.tolim.brainid.communal.web.autoconfigure;

import org.springdoc.core.customizers.GlobalOpenApiCustomizer;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;

@AutoConfiguration
@ConditionalOnProperty(name = "springdoc.api-docs.enabled", havingValue = "true")
public class SwaggerOperationIdAutoConfiguration {

    @Bean
    OperationCustomizer stableOperationIdCustomizer() {
        return (operation, handlerMethod) -> {
            String explicitOperationId = SwaggerOperationIds.explicitOperationId(handlerMethod);
            if (!explicitOperationId.isBlank()) {
                operation.setOperationId(explicitOperationId);
                return operation;
            }
            operation.setOperationId(SwaggerOperationIds.fromHandler(handlerMethod));
            return operation;
        };
    }

    // OperationCustomizer cannot see the current path, so path-based IDs resolve duplicates here.
    @Bean
    GlobalOpenApiCustomizer uniqueOperationIdCustomizer() {
        return SwaggerOperationIds::ensureUnique;
    }
}
