package cn.tolim.brainid.communal.web.cors;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;

class CorsWebConfigurationTest {

    @Test
    void registersNoCorsMappingWhenNoOriginsAreConfigured() {
        RecordingCorsRegistry registry = new RecordingCorsRegistry();
        CorsProperties properties = new CorsProperties(List.of(), List.of("GET"), List.of("*"), false, 1800);

        new WebCorsConfiguration(properties).addCorsMappings(registry);

        assertThat(registry.configurations()).isEmpty();
    }

    @Test
    void registersMappingFromConfiguredPropertiesWhenOriginsAreConfigured() {
        RecordingCorsRegistry registry = new RecordingCorsRegistry();
        CorsProperties properties = new CorsProperties(
                List.of("https://app.example.com"), List.of("GET", "POST"), List.of("Authorization"), true, 600);

        new WebCorsConfiguration(properties).addCorsMappings(registry);

        assertThat(registry.configurations()).containsOnlyKeys("/**");
        CorsConfiguration configuration = registry.configurations().get("/**");
        assertThat(configuration.getAllowedOrigins()).containsExactly("https://app.example.com");
        assertThat(configuration.getAllowedMethods()).containsExactly("GET", "POST");
        assertThat(configuration.getAllowedHeaders()).containsExactly("Authorization");
        assertThat(configuration.getAllowCredentials()).isTrue();
        assertThat(configuration.getMaxAge()).isEqualTo(600L);
    }

    @Test
    void registersWildcardOriginWhenCredentialsAreDisabled() {
        RecordingCorsRegistry registry = new RecordingCorsRegistry();
        CorsProperties properties = new CorsProperties(List.of("*"), List.of("GET"), List.of("*"), false, 1800);

        new WebCorsConfiguration(properties).addCorsMappings(registry);

        CorsConfiguration configuration = registry.configurations().get("/**");
        assertThat(configuration.getAllowedOrigins()).containsExactly("*");
        assertThat(configuration.getAllowCredentials()).isFalse();
    }

    private static final class RecordingCorsRegistry extends CorsRegistry {

        private Map<String, CorsConfiguration> configurations() {
            return getCorsConfigurations();
        }
    }
}