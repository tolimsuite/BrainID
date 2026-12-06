package cn.tolim.brainid.gateway;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;

class GatewayRoutePolicyTest {

    private static final String API_PREFIX = "/apis/brainid.tolim.cn/v1alpha1";

    @Test
    void everyGatewayRouteUsesTheApiPrefix() throws IOException {
        Properties properties = loadProperties();

        List<String> routePaths = properties.stringPropertyNames().stream()
                .filter(name -> name.startsWith(
                        "spring.cloud.gateway.server.webflux.routes["))
                .filter(name -> name.contains(".predicates["))
                .map(properties::getProperty)
                .flatMap(value -> Arrays.stream(value.split(",")))
                .map(String::trim)
                .filter(value -> value.startsWith("Path="))
                .map(value -> value.substring("Path=".length()))
                .toList();

        List<String> violations = new ArrayList<>();
        for (String path : routePaths) {
            if (!path.equals(API_PREFIX) && !path.startsWith(API_PREFIX + "/")) {
                violations.add(path);
            }
        }

        assertThat(routePaths).isNotEmpty();
        assertThat(violations).isEmpty();
    }

    @Test
    void defaultUpstreamsDoNotDependOnServiceDiscovery() throws IOException {
        Properties properties = loadProperties();

        assertThat(properties.getProperty("brainid.gateway.routes.oauth-uri"))
                .contains("http://localhost:9527")
                .doesNotContain("lb://");
        assertThat(properties.getProperty("brainid.gateway.routes.openapi-uri"))
                .contains("http://localhost:9525")
                .doesNotContain("lb://");
        assertThat(properties.getProperty("brainid.gateway.routes.mgpt-uri"))
                .contains("http://localhost:9526")
                .doesNotContain("lb://");
    }

    @Test
    void credentialedCorsUsesExplicitOrigins() throws IOException {
        Properties properties = loadProperties();
        String origins = properties.getProperty(
                "spring.cloud.gateway.server.webflux.globalcors."
                        + "cors-configurations.[/**].allowed-origin-patterns");
        String credentials = properties.getProperty(
                "spring.cloud.gateway.server.webflux.globalcors."
                        + "cors-configurations.[/**].allow-credentials");

        assertThat(credentials).isEqualTo("true");
        assertThat(origins)
                .contains("https://oauth.tolim.cn", "https://mgpt.tolim.cn",
                        "https://uc.tolim.cn", "http://localhost:4200")
                .doesNotContain("*");
    }

    private Properties loadProperties() throws IOException {
        Properties properties = new Properties();
        try (InputStream input = getClass().getClassLoader()
                .getResourceAsStream("config/application.properties")) {
            assertThat(input).isNotNull();
            properties.load(input);
        }
        return properties;
    }
}
