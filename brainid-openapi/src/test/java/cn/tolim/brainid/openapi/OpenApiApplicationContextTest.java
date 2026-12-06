package cn.tolim.brainid.openapi;

import cn.tolim.brainid.communal.security.autoconfigure.SaTokenWebAutoConfiguration;
import cn.tolim.brainid.communal.security.pat.PersonalAccessTokenAuthenticationFilter;
import cn.tolim.brainid.openapi.security.RestApiAuthenticationInterceptor;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(classes = OpenApiApplication.class)
@ActiveProfiles("test")
class OpenApiApplicationContextTest {

    @Autowired
    private ApplicationContext applicationContext;

    @DynamicPropertySource
    static void registerOpenApiProperties(DynamicPropertyRegistry registry) {
        registry.add("brainid.server.persistence", () -> 0);
        registry.add("brainid.grpc.enabled", () -> false);
        registry.add("brainid.auth.jwt.secret",
                () -> "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef");
        registry.add("brainid.auth.jwt.refresh.secret",
                () -> "abcdef0123456789abcdef0123456789abcdef0123456789abcdef0123456789");
        registry.add("brainid.crypto.reciprocal", () -> "context-test-reciprocal-key");
    }

    @Test
    void loadsWithPersonalAccessTokenSupport() {
        assertThat(applicationContext.getBean(OpenApiApplication.class)).isNotNull();
        assertThat(applicationContext.getBean(PersonalAccessTokenAuthenticationFilter.class))
                .isNotNull();
        assertThat(applicationContext.getBean(RestApiAuthenticationInterceptor.class))
                .isNotNull();
        // A global SaToken login interceptor would reject every application-credential request.
        assertThat(applicationContext.getBeanNamesForType(SaTokenWebAutoConfiguration.class))
                .isEmpty();
    }
}